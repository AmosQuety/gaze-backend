package com.gaze.photo;

import java.time.Instant;
import java.util.UUID;

/**
 * A photo as a moderator sees it. automaticCheck is what Cloudinary's check said, or null when it has not run. It
 * carries the owner's Gaze id and nothing else about them.
 */
public record PhotoReviewResponse(
        UUID id,
        String url,
        UUID ownerId,
        String moderationStatus,
        String automaticCheck,
        Instant uploadedAt,
        Instant reviewedAt) {

    static PhotoReviewResponse from(Photo photo) {
        return new PhotoReviewResponse(
                photo.getId(),
                photo.getImageUrl(),
                photo.getUserId(),
                photo.getModerationStatus(),
                photo.getAutomaticCheck(),
                photo.getCreatedAt(),
                photo.getReviewedAt());
    }
}
