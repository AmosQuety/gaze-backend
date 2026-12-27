package com.gaze.photo;

import com.gaze.shared.error.ApiException;
import com.gaze.shared.error.ErrorCode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Rules about a person's set of photos, with no HTTP or database code. */
public final class PhotoRules {

    public static final int MAX_PHOTOS = 5;

    private PhotoRules() {}

    static void requireRoomForOneMore(int photosSoFar) {
        if (photosSoFar >= MAX_PHOTOS) {
            throw new ApiException(ErrorCode.PHOTO_LIMIT_REACHED, "You can have at most " + MAX_PHOTOS + " photos");
        }
    }

    /** A new order must name every photo exactly once, so no photo can be lost or shown twice. */
    static void requireSamePhotos(List<Photo> current, List<UUID> newOrder) {
        Set<UUID> currentIds = new HashSet<>();
        current.forEach(photo -> currentIds.add(photo.getId()));
        Set<UUID> requested = new HashSet<>(newOrder);
        if (requested.size() != newOrder.size() || !requested.equals(currentIds)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "The new order must list each of your photos once");
        }
    }

    /**
     * Numbers the photos 0, 1, 2... in the given order and makes the first one the main photo. The caller saves the
     * cleared main flags before setting the new one, because the database allows one main photo per person.
     */
    static void renumber(List<Photo> inOrder) {
        for (int position = 0; position < inOrder.size(); position++) {
            inOrder.get(position).moveTo(position);
        }
    }
}
