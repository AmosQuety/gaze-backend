package com.gaze.profile;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

/** What a person shares about themselves and who they want to meet. Fields stay empty until onboarding fills them. */
@Entity
@Table(name = "profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profile {

    @Id
    private UUID id;

    private UUID userId;

    @Setter
    private String firstName;

    @Setter
    private LocalDate birthDate;

    @Setter
    private String gender;

    @Setter
    private String interestedIn;

    @Setter
    private String bio;

    @Setter
    private String city;

    @Setter
    private String country;

    @Setter
    private BigDecimal latitude;

    @Setter
    private BigDecimal longitude;

    @Setter
    private Integer maxDistanceKm;

    @Setter
    private Integer agePreferenceMin;

    @Setter
    private Integer agePreferenceMax;

    @Setter
    private String education;

    @Setter
    private String relationshipGoal;

    @UpdateTimestamp
    private Instant updatedAt;

    @Version
    private long version;

    @Override
    public boolean equals(Object other) {
        return other instanceof Profile profile && userId.equals(profile.getUserId());
    }

    @Override
    public int hashCode() {
        return userId.hashCode();
    }
}
