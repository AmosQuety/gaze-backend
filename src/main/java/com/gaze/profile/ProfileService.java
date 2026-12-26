package com.gaze.profile;

import com.gaze.account.AccountService;
import com.gaze.account.User;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.function.Consumer;

@ApplicationScoped
public class ProfileService {

    @Inject
    AccountService accounts;

    @Inject
    ProfileRepository profiles;

    /** Reading never creates anything: a new person gets an empty profile that lists what is missing. */
    @Transactional
    public ProfileResponse getMine() {
        Profile profile = accounts.findCurrentUser()
                .map(User::getId)
                .flatMap(profiles::findByUserId)
                .orElseGet(Profile::new);
        return ProfileResponse.from(profile);
    }

    @Transactional
    public ProfileResponse updateMine(ProfileUpdateRequest request) {
        User user = accounts.getOrCreateCurrentUser();
        Profile profile = profiles.lockOrCreate(user.getId());
        apply(request, profile);
        // Checked after merging, because a request may change only one half of a pair. A failure rolls everything back.
        ProfileRules.check(profile, LocalDate.now(ZoneOffset.UTC));
        return ProfileResponse.from(profile);
    }

    private static void apply(ProfileUpdateRequest request, Profile profile) {
        setIfPresent(request.firstName(), profile::setFirstName);
        setIfPresent(request.birthDate(), profile::setBirthDate);
        setIfPresent(request.gender(), profile::setGender);
        setIfPresent(request.interestedIn(), profile::setInterestedIn);
        setIfPresent(request.bio(), profile::setBio);
        setIfPresent(request.city(), profile::setCity);
        setIfPresent(request.country(), profile::setCountry);
        setIfPresent(request.latitude(), profile::setLatitude);
        setIfPresent(request.longitude(), profile::setLongitude);
        setIfPresent(request.maxDistanceKm(), profile::setMaxDistanceKm);
        setIfPresent(request.agePreferenceMin(), profile::setAgePreferenceMin);
        setIfPresent(request.agePreferenceMax(), profile::setAgePreferenceMax);
        setIfPresent(request.education(), profile::setEducation);
        setIfPresent(request.relationshipGoal(), profile::setRelationshipGoal);
    }

    private static <T> void setIfPresent(T value, Consumer<T> setter) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
