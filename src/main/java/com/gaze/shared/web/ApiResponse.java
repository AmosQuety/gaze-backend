package com.gaze.shared.web;

import java.time.Instant;

/** The envelope around every successful response. */
public record ApiResponse<T>(boolean success, String message, T data, Instant timestamp) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, "Request completed successfully", data, Instant.now());
    }
}
