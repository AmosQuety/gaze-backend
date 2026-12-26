package com.gaze.profile;

import com.gaze.shared.error.ApiException;
import com.gaze.shared.error.ErrorCode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Rules that look at the saved profile as a whole, not at one field of a request. */
final class ProfileRules {

    static final int MINIMUM_AGE = 18;

    private static final LocalDate EARLIEST_BIRTH_DATE = LocalDate.of(1900, 1, 1);

    private ProfileRules() {}

    static void check(Profile profile, LocalDate today) {
        requirePlausibleBirthDate(profile.getBirthDate());
        requireAdult(profile.getBirthDate(), today);
        requireOrderedAgeRange(profile.getAgePreferenceMin(), profile.getAgePreferenceMax());
        if ((profile.getLatitude() == null) != (profile.getLongitude() == null)) {
            throw invalid("Latitude and longitude must be given together");
        }
    }

    /** The fields still needed before the profile can be shown to other people. */
    static List<String> missingFields(Profile profile) {
        Map<String, Object> required = new LinkedHashMap<>();
        required.put("firstName", profile.getFirstName());
        required.put("birthDate", profile.getBirthDate());
        required.put("gender", profile.getGender());
        required.put("city", profile.getCity());
        required.put("bio", profile.getBio());
        return required.entrySet().stream()
                .filter(field ->
                        field.getValue() == null || field.getValue().toString().isBlank())
                .map(Map.Entry::getKey)
                .toList();
    }

    private static void requirePlausibleBirthDate(LocalDate birthDate) {
        if (birthDate != null && birthDate.isBefore(EARLIEST_BIRTH_DATE)) {
            throw invalid("The birth date is too far in the past");
        }
    }

    private static void requireAdult(LocalDate birthDate, LocalDate today) {
        if (birthDate != null && birthDate.isAfter(today.minusYears(MINIMUM_AGE))) {
            throw invalid("You must be at least " + MINIMUM_AGE + " years old");
        }
    }

    private static void requireOrderedAgeRange(Integer youngest, Integer oldest) {
        if (youngest != null && oldest != null && youngest > oldest) {
            throw invalid("The minimum preferred age cannot be above the maximum");
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, message);
    }
}
