package com.gaze.profile;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** A partial update: a field that is missing or null keeps its saved value. */
public record ProfileUpdateRequest(
        @Size(max = 50) @Pattern(regexp = NOT_BLANK, message = "must not be blank")
        String firstName,

        LocalDate birthDate,

        @Size(max = 30) @Pattern(regexp = NOT_BLANK, message = "must not be blank")
        String gender,

        @Size(max = 30) @Pattern(regexp = NOT_BLANK, message = "must not be blank")
        String interestedIn,

        @Size(max = 500) @Pattern(regexp = STORABLE, message = "contains an invalid character")
        String bio,

        @Size(max = 100) @Pattern(regexp = NOT_BLANK, message = "must not be blank")
        String city,

        @Size(max = 100) @Pattern(regexp = STORABLE, message = "contains an invalid character")
        String country,

        @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @Min(1) @Max(500) Integer maxDistanceKm,
        @Min(ProfileRules.MINIMUM_AGE) @Max(120) Integer agePreferenceMin,
        @Min(ProfileRules.MINIMUM_AGE) @Max(120) Integer agePreferenceMax,

        @Size(max = 100) @Pattern(regexp = STORABLE, message = "contains an invalid character")
        String education,

        @Size(max = 50) @Pattern(regexp = STORABLE, message = "contains an invalid character")
        String relationshipGoal) {

    // PostgreSQL cannot store the NUL character (x00) in text
    private static final String STORABLE = "[^\\x00]*+";
    private static final String NOT_BLANK = "\\s*+[^\\s\\x00][^\\x00]*+";
}
