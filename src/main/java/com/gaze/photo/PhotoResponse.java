package com.gaze.photo;

import java.util.UUID;

/** A photo as its owner sees it. moderationStatus is PENDING until moderation is built. */
public record PhotoResponse(UUID id, String url, int position, boolean primary, String moderationStatus) {

    static PhotoResponse from(Photo photo) {
        return new PhotoResponse(
                photo.getId(),
                photo.getImageUrl(),
                photo.getDisplayOrder(),
                photo.isPrimary(),
                photo.getModerationStatus());
    }
}
