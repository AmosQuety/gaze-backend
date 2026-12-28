package com.gaze.photo;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import io.smallrye.jwt.build.Jwt;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class PhotoReviewApiTest {

    private static final String PHOTOS = "/api/v1/profiles/photos";
    private static final String REVIEW = "/api/v1/admin/photos";
    private static final String NOTIFICATIONS = "/api/v1/cloudinary/notifications";

    private final String owner = "owner-" + UUID.randomUUID();
    private final String moderator = "moderator-" + UUID.randomUUID();

    @Inject
    Cloudinary cloudinary;

    @Inject
    EntityManager entityManager;

    @Test
    void refusesEveryoneButModerators() {
        String photoId = addPhoto(owner, upload(owner));
        as(owner).get("/api/v1/admin/access").then().statusCode(200).body("data.canReviewPhotos", equalTo(false));
        as(owner).get(REVIEW).then().statusCode(403).body("code", equalTo("AUTH_FORBIDDEN"));
        review(owner, photoId, "APPROVED").statusCode(403).body("code", equalTo("AUTH_FORBIDDEN"));
        // Someone who has never used Gaze has no role at all
        as("stranger-" + UUID.randomUUID()).get(REVIEW).then().statusCode(403);
        given().get(REVIEW).then().statusCode(401);
        photoOf(owner).body("data[0].moderationStatus", equalTo("PENDING"));
    }

    @Test
    void aModeratorApprovesAPhotoAndTheDecisionIsAudited() {
        String photoId = addPhoto(owner, upload(owner));
        makeModerator(moderator);
        as(moderator).get("/api/v1/admin/access").then().body("data.canReviewPhotos", equalTo(true));
        as(moderator).get(REVIEW).then().statusCode(200).body("data.id", hasItem(photoId));

        review(moderator, photoId, "APPROVED")
                .statusCode(200)
                .body("data.moderationStatus", equalTo("APPROVED"))
                .body("data.reviewedAt", notNullValue());
        photoOf(owner).body("data[0].moderationStatus", equalTo("APPROVED"));
        as(moderator).get(REVIEW).then().body("data.id", not(hasItem(photoId)));
        as(moderator).get(REVIEW + "?status=APPROVED").then().body("data.id", hasItem(photoId));

        List<?> audit = entityManager
                .createNativeQuery("""
                        SELECT a.action, a.metadata ->> 'previousStatus'
                        FROM admin_audit_logs a JOIN users u ON u.id = a.admin_user_id
                        WHERE a.entity_id = :photo AND u.authhub_user_id = :moderator""")
                .setParameter("photo", UUID.fromString(photoId))
                .setParameter("moderator", moderator)
                .getResultList();
        assertEquals(1, audit.size());
        Object[] row = (Object[]) audit.getFirst();
        assertEquals("PHOTO_APPROVED", row[0]);
        assertEquals("PENDING", row[1]);
    }

    @Test
    void refusesADecisionThatIsNotApproveOrReject() {
        String photoId = addPhoto(owner, upload(owner));
        makeModerator(moderator);
        review(moderator, photoId, "MAYBE").statusCode(400).body("code", equalTo("VALIDATION_FAILED"));
        review(moderator, UUID.randomUUID().toString(), "APPROVED")
                .statusCode(404)
                .body("code", equalTo("PHOTO_NOT_FOUND"));
        as(moderator).get(REVIEW + "?status=GONE").then().statusCode(400);
    }

    @Test
    void anAutomaticApprovalIsEnough() {
        String publicId = upload(owner);
        addPhoto(owner, publicId);
        notify(uploadNotification(publicId, "approved")).statusCode(200);
        photoOf(owner).body("data[0].moderationStatus", equalTo("APPROVED"));
    }

    @Test
    void anAutomaticRejectionWaitsForAModeratorAndComesFirst() {
        addPhoto(owner, upload(owner));
        String flagged = upload(owner);
        String flaggedId = addPhoto(owner, flagged);
        notify(uploadNotification(flagged, "rejected")).statusCode(200);
        makeModerator(moderator);
        as(moderator)
                .get(REVIEW)
                .then()
                .body("data[0].automaticCheck", equalTo("REJECTED"))
                .body("data.id", hasItem(flaggedId));
        List<String> statuses = as(owner).get(PHOTOS).then().extract().path("data.moderationStatus");
        assertEquals(List.of("PENDING", "PENDING"), statuses);
    }

    @Test
    void aResultThatArrivesBeforeTheAppConfirmsIsKept() {
        String publicId = upload(owner);
        notify(uploadNotification(publicId, "approved")).statusCode(200);
        addPhoto(owner, publicId);
        photoOf(owner).body("data[0].moderationStatus", equalTo("APPROVED"));
    }

    @Test
    void aLaterAutomaticResultNeverOverridesAModerator() {
        String publicId = upload(owner);
        String photoId = addPhoto(owner, publicId);
        makeModerator(moderator);
        review(moderator, photoId, "REJECTED").statusCode(200);
        notify(moderationNotification(publicId, "approved")).statusCode(200);
        photoOf(owner).body("data[0].moderationStatus", equalTo("REJECTED"));
    }

    @Test
    void ignoresAManualReviewInCloudinarysConsole() {
        String publicId = upload(owner);
        addPhoto(owner, publicId);
        String body = "{\"notification_type\":\"moderation\",\"public_id\":\"" + publicId
                + "\",\"moderation_kind\":\"manual\",\"moderation_status\":\"approved\"}";
        notify(body).statusCode(200);
        photoOf(owner).body("data[0].moderationStatus", equalTo("PENDING"));
    }

    @Test
    void refusesANotificationCloudinaryDidNotSign() {
        String publicId = upload(owner);
        addPhoto(owner, publicId);
        String body = uploadNotification(publicId, "approved");
        String now = Long.toString(Instant.now().getEpochSecond());
        send(body, now, "0".repeat(40)).statusCode(401).body("code", equalTo("NOTIFICATION_INVALID"));
        given().contentType(ContentType.JSON)
                .body(body)
                .post(NOTIFICATIONS)
                .then()
                .statusCode(401);
        // Signed, but three hours ago
        String old = Long.toString(Instant.now().minusSeconds(3 * 3600).getEpochSecond());
        send(body, old, sign(body, old, "SHA-1")).statusCode(401);
        photoOf(owner).body("data[0].moderationStatus", equalTo("PENDING"));
    }

    @Test
    void acceptsASha256Signature() {
        String publicId = upload(owner);
        addPhoto(owner, publicId);
        String body = uploadNotification(publicId, "approved");
        String now = Long.toString(Instant.now().getEpochSecond());
        send(body, now, sign(body, now, "SHA-256")).statusCode(200);
        photoOf(owner).body("data[0].moderationStatus", equalTo("APPROVED"));
    }

    @Test
    void ignoresFilesOutsideGazesFolder() {
        notify(uploadNotification("someone-else/picture", "approved")).statusCode(200);
        Number kept = (Number) entityManager
                .createNativeQuery(
                        "SELECT count(*) FROM photo_automatic_checks WHERE cloudinary_public_id = 'someone-else/picture'")
                .getSingleResult();
        assertEquals(0, kept.intValue());
    }

    @Test
    void doesNotAskForACheckUntilOneIsConfigured() {
        Map<String, String> fields =
                as(owner).post(PHOTOS + "/upload-signature").then().extract().path("data.fields");
        assertTrue(!fields.containsKey("moderation") && !fields.containsKey("notification_url"));
    }

    private static String uploadNotification(String publicId, String status) {
        return "{\"notification_type\":\"upload\",\"public_id\":\"" + publicId
                + "\",\"moderation\":[{\"kind\":\"aws_rek\",\"status\":\"" + status + "\"}]}";
    }

    private static String moderationNotification(String publicId, String status) {
        return "{\"notification_type\":\"moderation\",\"public_id\":\"" + publicId
                + "\",\"moderation_kind\":\"aws_rek\",\"moderation_status\":\"" + status + "\"}";
    }

    private static ValidatableResponse notify(String body) {
        String now = Long.toString(Instant.now().getEpochSecond());
        return send(body, now, sign(body, now, "SHA-1"));
    }

    private static ValidatableResponse send(String body, String timestamp, String signature) {
        return given().contentType(ContentType.JSON)
                .header("X-Cld-Timestamp", timestamp)
                .header("X-Cld-Signature", signature)
                .body(body.getBytes(StandardCharsets.UTF_8))
                .post(NOTIFICATIONS)
                .then();
    }

    /** What Cloudinary does: a hex digest of the body, then the timestamp, then the API secret. */
    private static String sign(String body, String timestamp, String algorithm) {
        try {
            byte[] digest = MessageDigest.getInstance(algorithm)
                    .digest((body + timestamp + "test-secret").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private void makeModerator(String who) {
        // Creates the account the way the app does, then promotes it the way an operator would, in the database
        as(who).post(PHOTOS + "/upload-signature").then().statusCode(200);
        QuarkusTransaction.requiringNew()
                .run(() -> entityManager
                        .createNativeQuery("UPDATE users SET role = 'MODERATOR' WHERE authhub_user_id = :who")
                        .setParameter("who", who)
                        .executeUpdate());
    }

    private static ValidatableResponse review(String who, String photoId, String decision) {
        return as(who).contentType(ContentType.JSON)
                .body(Map.of("decision", decision))
                .post(REVIEW + "/" + photoId + "/review")
                .then();
    }

    private ValidatableResponse photoOf(String who) {
        return as(who).get(PHOTOS).then().statusCode(200);
    }

    private static String upload(String who) {
        return as(who).post(PHOTOS + "/upload-signature")
                .then()
                .statusCode(200)
                .extract()
                .path("data.publicId");
    }

    private String addPhoto(String who, String publicId) {
        String signature = cloudinary.sign(Map.of("public_id", publicId, "version", "7"));
        List<String> ids = as(who).contentType(ContentType.JSON)
                .body(Map.of("publicId", publicId, "version", 7, "signature", signature))
                .post(PHOTOS)
                .then()
                .statusCode(201)
                .extract()
                .path("data.id");
        return ids.getLast();
    }

    private static RequestSpecification as(String who) {
        return given().auth().oauth2(Jwt.subject(who).claim("sid", "session").sign());
    }
}
