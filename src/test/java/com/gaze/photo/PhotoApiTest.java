package com.gaze.photo;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.smallrye.jwt.build.Jwt;
import jakarta.inject.Inject;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

@QuarkusTest
class PhotoApiTest {

    private static final String PHOTOS = "/api/v1/profiles/photos";

    private final String person = "person-" + UUID.randomUUID();

    @Inject
    Cloudinary cloudinary;

    @Test
    void refusesARequestWithoutAToken() {
        given().get(PHOTOS).then().statusCode(401).body("code", equalTo("AUTH_INVALID_TOKEN"));
    }

    @Test
    void showsANewPersonNoPhotos() {
        as(person).get(PHOTOS).then().statusCode(200).body("data", hasSize(0));
    }

    @Test
    void signsAnUploadIntoThePersonsOwnFolder() {
        ValidatableResponse signed =
                as(person).post(PHOTOS + "/upload-signature").then().statusCode(200);
        String publicId = signed.extract().path("data.publicId");
        Map<String, String> fields = signed.extract().path("data.fields");
        signed.body("data.uploadUrl", equalTo("http://127.0.0.1:1/v1_1/test-cloud/image/upload"))
                .body("data.apiKey", equalTo("test-key"))
                .body("data.publicId", startsWith("gaze/users/"))
                .body("data.signature", equalTo(cloudinary.sign(fields)));
        assertEquals(publicId, fields.get("public_id"));
        assertEquals("false", fields.get("overwrite"));
    }

    @Test
    void addsAConfirmedUploadAndMakesTheFirstOneTheMainPhoto() {
        String first = upload(person);
        String second = upload(person);
        add(person, first).statusCode(201).body("data", hasSize(1)).body("data[0].primary", equalTo(true));
        add(person, second)
                .statusCode(201)
                .body("data", hasSize(2))
                .body("data.primary", contains(true, false))
                .body("data.position", contains(0, 1))
                .body(
                        "data[1].url",
                        equalTo("https://res.cloudinary.com/test-cloud/image/upload/f_auto,q_auto/v7/" + second))
                .body("data[1].moderationStatus", equalTo("PENDING"));
        as(person).get(PHOTOS).then().body("data", hasSize(2));
    }

    @Test
    void refusesAnUploadCloudinaryDidNotConfirm() {
        String publicId = upload(person);
        given().auth()
                .oauth2(tokenFor(person))
                .contentType(ContentType.JSON)
                .body(Map.of("publicId", publicId, "version", 7, "signature", "0".repeat(40)))
                .post(PHOTOS)
                .then()
                .statusCode(422)
                .body("code", equalTo("PHOTO_UPLOAD_INVALID"));
    }

    @Test
    void refusesAnotherPersonsUpload() {
        String theirs = upload("person-" + UUID.randomUUID());
        add(person, theirs).statusCode(422).body("code", equalTo("PHOTO_UPLOAD_INVALID"));
    }

    @Test
    void refusesTheSameUploadTwice() {
        String publicId = upload(person);
        add(person, publicId).statusCode(201);
        add(person, publicId).statusCode(409).body("code", equalTo("PHOTO_ALREADY_ADDED"));
    }

    @Test
    void stopsAtFivePhotos() {
        for (int i = 0; i < PhotoRules.MAX_PHOTOS; i++) {
            add(person, upload(person)).statusCode(201);
        }
        as(person)
                .post(PHOTOS + "/upload-signature")
                .then()
                .statusCode(409)
                .body("code", equalTo("PHOTO_LIMIT_REACHED"));
    }

    @Test
    void keepsTheLimitWhenUploadsArriveTogether() throws Exception {
        List<String> uploads =
                IntStream.range(0, 8).mapToObj(i -> upload(person)).toList();
        int added = 0;
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Future<Integer>> attempts = uploads.stream()
                    .map(publicId ->
                            pool.submit(() -> add(person, publicId).extract().statusCode()))
                    .toList();
            for (Future<Integer> attempt : attempts) {
                added += attempt.get() == 201 ? 1 : 0;
            }
        }
        assertEquals(PhotoRules.MAX_PHOTOS, added);
        as(person).get(PHOTOS).then().body("data", hasSize(PhotoRules.MAX_PHOTOS));
    }

    @Test
    void reordersAndMovesTheMainPhoto() {
        add(person, upload(person));
        add(person, upload(person));
        List<String> ids = add(person, upload(person)).extract().path("data.id");
        List<String> reversed = List.of(ids.get(2), ids.get(1), ids.get(0));
        given().auth()
                .oauth2(tokenFor(person))
                .contentType(ContentType.JSON)
                .body(Map.of("photoIds", reversed))
                .put(PHOTOS + "/order")
                .then()
                .statusCode(200)
                .body("data.id", contains(reversed.toArray()))
                .body("data.primary", contains(true, false, false));
    }

    @Test
    void refusesAnOrderThatLeavesOutOrRepeatsAPhoto() {
        add(person, upload(person));
        List<String> ids = add(person, upload(person)).extract().path("data.id");
        for (List<String> bad : List.of(List.of(ids.get(0)), List.of(ids.get(0), ids.get(0)))) {
            given().auth()
                    .oauth2(tokenFor(person))
                    .contentType(ContentType.JSON)
                    .body(Map.of("photoIds", bad))
                    .put(PHOTOS + "/order")
                    .then()
                    .statusCode(400)
                    .body("code", equalTo("VALIDATION_FAILED"));
        }
    }

    @Test
    void deletingTheMainPhotoPromotesTheNextOne() {
        add(person, upload(person));
        List<String> ids = add(person, upload(person)).extract().path("data.id");
        as(person)
                .delete(PHOTOS + "/" + ids.get(0))
                .then()
                .statusCode(200)
                .body("data.id", contains(ids.get(1)))
                .body("data[0].primary", equalTo(true))
                .body("data[0].position", equalTo(0));
    }

    @Test
    void neverShowsOrDeletesAnotherPersonsPhotos() {
        String other = "person-" + UUID.randomUUID();
        String theirPhoto = add(other, upload(other)).extract().path("data[0].id");
        as(person).get(PHOTOS).then().body("data", hasSize(0));
        as(person).delete(PHOTOS + "/" + theirPhoto).then().statusCode(404).body("code", equalTo("PHOTO_NOT_FOUND"));
        as(other).get(PHOTOS).then().body("data", hasSize(1));
    }

    @Test
    void givesEachUploadItsOwnId() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            ids.add(upload(person));
        }
        assertEquals(3, ids.size());
    }

    /** Asks for a signature and returns the public id Cloudinary would store the file under. */
    private static String upload(String who) {
        return as(who).post(PHOTOS + "/upload-signature")
                .then()
                .statusCode(200)
                .extract()
                .path("data.publicId");
    }

    /** Sends what the app sends after Cloudinary has stored the file, with the signature Cloudinary would return. */
    private ValidatableResponse add(String who, String publicId) {
        String signature = cloudinary.sign(Map.of("public_id", publicId, "version", "7"));
        return given().auth()
                .oauth2(tokenFor(who))
                .contentType(ContentType.JSON)
                .body(Map.of("publicId", publicId, "version", 7, "signature", signature))
                .post(PHOTOS)
                .then();
    }

    private static io.restassured.specification.RequestSpecification as(String who) {
        return given().auth().oauth2(tokenFor(who));
    }

    private static String tokenFor(String who) {
        return Jwt.subject(who).claim("sid", "session").sign();
    }
}
