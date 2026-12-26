package com.gaze.shared.error;

/** Every error code the API can return, with its HTTP status. Clients switch on the name, so do not rename one. */
public enum ErrorCode {
    VALIDATION_FAILED(400),
    AUTH_INVALID_TOKEN(401),
    AUTH_TOKEN_EXPIRED(401),
    AUTH_FORBIDDEN(403),
    ACCOUNT_SUSPENDED(403),
    INTERNAL_ERROR(500);

    private final int status;

    ErrorCode(int status) {
        this.status = status;
    }

    public int status() {
        return status;
    }
}
