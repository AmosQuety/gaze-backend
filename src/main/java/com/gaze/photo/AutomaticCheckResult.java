package com.gaze.photo;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;

/**
 * Reads the automatic check's result from a Cloudinary notification. An upload notification lists its checks in a
 * "moderation" array; a later moderation notification has moderation_kind and moderation_status. A manual review in
 * Cloudinary's own console is not an automatic check, so it is ignored: moderators decide in Gaze.
 */
final class AutomaticCheckResult {

    private AutomaticCheckResult() {}

    static Optional<String> from(JsonNode notification) {
        if (notification.hasNonNull("moderation_status")) {
            return result(
                    notification.path("moderation_kind").asText(""),
                    notification.path("moderation_status").asText(""));
        }
        Optional<String> latest = Optional.empty();
        for (JsonNode check : notification.path("moderation")) {
            Optional<String> result =
                    result(check.path("kind").asText(""), check.path("status").asText(""));
            if (result.isPresent()) {
                latest = result;
            }
        }
        return latest;
    }

    private static Optional<String> result(String kind, String status) {
        if (kind.isEmpty() || "manual".equals(kind)) {
            return Optional.empty();
        }
        return switch (status) {
            case "approved" -> Optional.of("APPROVED");
            case "rejected" -> Optional.of("REJECTED");
            default -> Optional.empty();
        };
    }
}
