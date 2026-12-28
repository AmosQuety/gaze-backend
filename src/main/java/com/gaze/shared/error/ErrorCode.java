package com.gaze.shared.error;

/** Every error code the API can return, with its HTTP status. Clients switch on the name, so do not rename one. */
public enum ErrorCode {
    VALIDATION_FAILED(400),
    AUTH_INVALID_TOKEN(401),
    AUTH_TOKEN_EXPIRED(401),
    AUTH_FORBIDDEN(403),
    ACCOUNT_SUSPENDED(403),
    PHOTO_NOT_FOUND(404),
    PHOTO_LIMIT_REACHED(409),
    PHOTO_ALREADY_ADDED(409),
    PHOTO_UPLOAD_INVALID(422),
    NOTIFICATION_INVALID(401),
    PHOTOS_UNAVAILABLE(503),
    INTERNAL_ERROR(500);

    private final int status;

    ErrorCode(int status) {
        this.status = status;
    }

    public int status() {
        return status;
    }
}
