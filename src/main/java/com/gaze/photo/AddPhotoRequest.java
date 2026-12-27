package com.gaze.photo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** Copied from Cloudinary's answer to the upload: public_id, version and signature. */
public record AddPhotoRequest(
        @NotNull @Pattern(regexp = "[A-Za-z0-9_/-]{1,255}", message = "is not a Gaze photo id")
        String publicId,

        @NotNull @Positive Long version,

        @NotNull @Pattern(regexp = "[0-9a-f]{40}", message = "is not a Cloudinary signature")
        String signature) {}
