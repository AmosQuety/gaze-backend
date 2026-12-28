package com.gaze.photo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaze.shared.error.ApiException;
import com.gaze.shared.error.ErrorCode;
import com.gaze.shared.web.ApiResponse;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.jboss.logging.Logger;

/**
 * Cloudinary calls this with the result of its automatic check. It carries no token, so only Cloudinary's signature
 * proves where it came from; anything unsigned is refused.
 */
@Path(Cloudinary.NOTIFICATION_PATH)
@PermitAll
public class CloudinaryNotificationResource {

    private static final Logger LOG = Logger.getLogger(CloudinaryNotificationResource.class);

    @Inject
    Cloudinary cloudinary;

    @Inject
    PhotoReviewStore reviews;

    @Inject
    ObjectMapper json;

    public record Received(boolean received) {}

    @POST
    @Consumes(MediaType.WILDCARD)
    public ApiResponse<Received> receive(
            byte[] body,
            @HeaderParam("X-Cld-Timestamp") String timestamp,
            @HeaderParam("X-Cld-Signature") String signature) {
        Instant now = Instant.now();
        if (body == null || !cloudinary.isGenuineNotification(body, timestamp, signature, now)) {
            throw new ApiException(ErrorCode.NOTIFICATION_INVALID, "This notification is not signed by Cloudinary");
        }
        JsonNode notification;
        try {
            notification = json.readTree(body);
        } catch (IOException unreadable) {
            LOG.warn("Cloudinary sent a signed notification that is not JSON");
            return ApiResponse.success(new Received(false));
        }
        String publicId = notification.path("public_id").asText(null);
        Optional<String> result = AutomaticCheckResult.from(notification);
        if (publicId != null && result.isPresent()) {
            reviews.recordAutomaticCheck(publicId, result.get(), now);
        }
        // Other notifications, such as uploads without a check, need nothing; answering 200 stops Cloudinary retrying
        return ApiResponse.success(new Received(true));
    }
}
