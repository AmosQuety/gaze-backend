package com.gaze.profile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The owner's view of their own profile. It holds the exact birth date and location, so never return it for another
 * person: discovery needs its own response with an age and a rough distance.
 */
public record ProfileResponse(
        boolean profileComplete,
        List<String> missingFields,
        String firstName,
        LocalDate birthDate,
        String gender,
        String interestedIn,
        String bio,
        String city,
        String country,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer maxDistanceKm,
        Integer agePreferenceMin,
        Integer agePreferenceMax,
        String education,
        String relationshipGoal) {

    static ProfileResponse from(Profile profile) {
        List<String> missing = ProfileRules.missingFields(profile);
        return new ProfileResponse(
                missing.isEmpty(),
                missing,
                profile.getFirstName(),
                profile.getBirthDate(),
                profile.getGender(),
                profile.getInterestedIn(),
                profile.getBio(),
                profile.getCity(),
                profile.getCountry(),
                profile.getLatitude(),
                profile.getLongitude(),
                profile.getMaxDistanceKm(),
                profile.getAgePreferenceMin(),
                profile.getAgePreferenceMax(),
                profile.getEducation(),
                profile.getRelationshipGoal());
    }
}
