package com.gaze.shared.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;

/** The error counterpart of ApiResponse. "fields" maps each invalid field to its problem. */
public record ErrorResponse(
        boolean success,
        String message,
        String code,
        String requestId,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> fields,
        Instant timestamp) {

    static ErrorResponse of(String code, String message, String requestId, Map<String, String> fields) {
        return new ErrorResponse(false, message, code, requestId, fields, Instant.now());
    }
}
