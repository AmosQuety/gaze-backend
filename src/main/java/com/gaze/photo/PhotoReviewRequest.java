package com.gaze.photo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** A moderator's decision on one photo. */
public record PhotoReviewRequest(
        @NotNull @Pattern(regexp = "APPROVED|REJECTED", message = "must be APPROVED or REJECTED")
        String decision) {}
