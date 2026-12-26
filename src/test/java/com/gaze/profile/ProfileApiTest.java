package com.gaze.profile;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.smallrye.jwt.build.Jwt;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ProfileApiTest {

    private static final String MY_PROFILE = "/api/v1/profiles/me";

    private final String person = "person-" + UUID.randomUUID();

    @Inject
    EntityManager entityManager;

    @Test
    void refusesARequestWithoutAToken() {
        given().get(MY_PROFILE).then().statusCode(401).body("code", equalTo("AUTH_INVALID_TOKEN"));
    }

    @Test
    void refusesARefreshToken() {
        String refreshToken = Jwt.subject(person)
                .claim("sid", "session")
                .claim("type", "refresh")
                .sign();
        given().auth().oauth2(refreshToken).get(MY_PROFILE).then().statusCode(401);
    }

    @Test
    void refusesAnIdTokenAndAnImpersonationToken() {
        String idToken = Jwt.subject(person).audience("another-app").sign();
        given().auth().oauth2(idToken).get(MY_PROFILE).then().statusCode(401);
        String impersonation = Jwt.subject(person)
                .claim("sid", "session")
                .claim("act", Map.of("sub", "admin"))
                .sign();
        given().auth().oauth2(impersonation).get(MY_PROFILE).then().statusCode(401);
    }

    @Test
    void refusesTextAndDatesTheDatabaseCannotHold() {
        save(person, "{\"bio\":\"a\\u0000b\"}").statusCode(400).body("fields.bio", notNullValue());
        save(person, "{\"firstName\":\"a\\u0000b\"}").statusCode(400).body("fields.firstName", notNullValue());
        save(person, "{\"birthDate\":\"0001-01-01\"}").statusCode(400);
        save(person, "{\"bio\":\"Two\\nlines\"}").statusCode(200);
    }

    @Test
    void refusesATokenFromAnotherIssuer() {
        String foreignToken = Jwt.subject(person)
                .claim("sid", "session")
                .issuer("https://someone-else.example")
                .sign();
        given().auth().oauth2(foreignToken).get(MY_PROFILE).then().statusCode(401);
    }

    @Test
    void showsANewPersonAnEmptyProfile() {
        given().auth()
                .oauth2(tokenFor(person))
                .get(MY_PROFILE)
                .then()
                .statusCode(200)
                .body("data.profileComplete", equalTo(false))
                .body("data.missingFields", hasItem("firstName"));
    }

    @Test
    void keepsEarlierValuesWhenAnotherFieldIsSaved() {
        save(person, "{\"firstName\":\"Amina\"}").statusCode(200);
        save(person, "{\"city\":\"Kampala\"}")
                .statusCode(200)
                .body("data.firstName", equalTo("Amina"))
                .body("data.city", equalTo("Kampala"))
                .body("data.missingFields", not(hasItem("firstName")));
    }

    @Test
    void neverShowsOnePersonsProfileToAnother() {
        save(person, "{\"firstName\":\"Amina\"}").statusCode(200);
        given().auth()
                .oauth2(tokenFor("other-" + person))
                .get(MY_PROFILE)
                .then()
                .statusCode(200)
                .body("data.firstName", equalTo(null));
    }

    @Test
    void acceptsSomeoneOnTheirEighteenthBirthdayButNotTheDayBefore() {
        LocalDate eighteenToday = LocalDate.now(ZoneOffset.UTC).minusYears(18);
        save(person, "{\"birthDate\":\"" + eighteenToday.plusDays(1) + "\"}")
                .statusCode(400)
                .body("code", equalTo("VALIDATION_FAILED"));
        save(person, "{\"birthDate\":\"" + eighteenToday + "\"}").statusCode(200);
    }

    @Test
    void checksAPreferredAgeAgainstTheOneAlreadySaved() {
        save(person, "{\"agePreferenceMax\":30}").statusCode(200);
        save(person, "{\"agePreferenceMin\":31}").statusCode(400);
        given().auth().oauth2(tokenFor(person)).get(MY_PROFILE).then().body("data.agePreferenceMin", equalTo(null));
    }

    @Test
    void namesTheInvalidField() {
        save(person, "{\"firstName\":\"  \"}")
                .statusCode(400)
                .body("fields.firstName", notNullValue())
                .body("requestId", notNullValue());
    }

    @Test
    void refusesUnreadableJson() {
        save(person, "{\"birthDate\":\"yesterday\"}").statusCode(400).body("code", notNullValue());
        save(person, "{not json").statusCode(400).body("code", notNullValue());
    }

    @Test
    void refusesASuspendedAccount() {
        save(person, "{\"firstName\":\"Amina\"}").statusCode(200);
        QuarkusTransaction.requiringNew()
                .run(() -> entityManager
                        .createNativeQuery("UPDATE users SET account_status = 'SUSPENDED' WHERE authhub_user_id = :id")
                        .setParameter("id", person)
                        .executeUpdate());
        given().auth()
                .oauth2(tokenFor(person))
                .get(MY_PROFILE)
                .then()
                .statusCode(403)
                .body("code", equalTo("ACCOUNT_SUSPENDED"));
    }

    @Test
    void createsOneAccountWhenFirstSavesArriveTogether() throws Exception {
        try (var pool = Executors.newFixedThreadPool(8)) {
            var saves = IntStream.range(0, 8)
                    .mapToObj(i -> pool.submit(
                            () -> save(person, "{\"city\":\"Gulu\"}").extract().statusCode()))
                    .toList();
            for (Future<Integer> save : saves) {
                assertEquals(200, save.get());
            }
        }
    }

    private static ValidatableResponse save(String person, String body) {
        return given().auth()
                .oauth2(tokenFor(person))
                .contentType(ContentType.JSON)
                .body(body)
                .patch(MY_PROFILE)
                .then();
    }

    private static String tokenFor(String person) {
        return Jwt.subject(person)
                .claim("sid", "session")
                .claim("email", "person@example.com")
                .sign();
    }
}
