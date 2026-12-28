package com.gaze.account;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A Gaze account. AuthHub owns the identity and password; this row links to it. Created by {@link UserRepository}. */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    private UUID id;

    private String authhubUserId;

    private String email;

    @Enumerated(EnumType.STRING)
    private AccountStatus accountStatus;

    @Enumerated(EnumType.STRING)
    private Role role;

    private Instant deletedAt;

    /** Moderators and super admins review photos. */
    public boolean canReviewPhotos() {
        return role.canReviewPhotos();
    }

    boolean canUseTheApp() {
        return deletedAt == null && accountStatus.canUseTheApp();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof User user && authhubUserId.equals(user.getAuthhubUserId());
    }

    @Override
    public int hashCode() {
        return authhubUserId.hashCode();
    }
}
