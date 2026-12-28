package com.gaze.photo;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import io.smallrye.jwt.build.Jwt;
import jakarta.inject.Inject;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** With the add-on configured, every upload asks Cloudinary for the check and says where to send the result. */
@QuarkusTest
@TestProfile(AutomaticCheckSigningTest.WithAutomaticCheck.class)
class AutomaticCheckSigningTest {

    public static class WithAutomaticCheck implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(
                    "gaze.cloudinary.moderation", "aws_rek",
                    "gaze.cloudinary.public-api-url", "https://gaze.test/");
        }
    }

    @Inject
    Cloudinary cloudinary;

    @Test
    void signsTheCheckAndTheNotificationAddress() {
        ValidatableResponse signed = given().auth()
                .oauth2(Jwt.subject("person-" + UUID.randomUUID())
                        .claim("sid", "session")
                        .sign())
                .post("/api/v1/profiles/photos/upload-signature")
                .then()
                .statusCode(200);
        Map<String, String> fields = signed.extract().path("data.fields");
        assertEquals("aws_rek", fields.get("moderation"));
        assertEquals("https://gaze.test/api/v1/cloudinary/notifications", fields.get("notification_url"));
        assertEquals(cloudinary.sign(fields), signed.extract().path("data.signature"));
    }
}
