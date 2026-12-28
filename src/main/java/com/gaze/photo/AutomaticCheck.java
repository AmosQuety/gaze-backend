package com.gaze.photo;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Cloudinary's check of an upload the app has not confirmed yet. Removed once the photo is added. */
@Entity
@Table(name = "photo_automatic_checks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class AutomaticCheck {

    @Id
    private String cloudinaryPublicId;

    private String result;

    private Instant checkedAt;

    AutomaticCheck(String cloudinaryPublicId, String result, Instant checkedAt) {
        this.cloudinaryPublicId = cloudinaryPublicId;
        this.result = result;
        this.checkedAt = checkedAt;
    }

    void update(String newResult, Instant at) {
        result = newResult;
        checkedAt = at;
    }
}
