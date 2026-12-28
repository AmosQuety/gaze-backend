package com.gaze.account;

/** What a person may do in Gaze. Set in the database; the app cannot change it. */
public enum Role {
    USER,
    MODERATOR,
    SUPER_ADMIN;

    boolean canReviewPhotos() {
        return this == MODERATOR || this == SUPER_ADMIN;
    }
}
