package com.gaze.photo;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/** One profile photo. The file itself is in Cloudinary; this row says whose it is and where it goes in the profile. */
@Entity
@Table(name = "profile_photos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Photo {

    @Id
    private UUID id;

    private UUID userId;

    private String cloudinaryPublicId;

    private String imageUrl;

    private int displayOrder;

    private boolean isPrimary;

    private String moderationStatus;

    @CreationTimestamp
    private Instant createdAt;

    Photo(UUID userId, String cloudinaryPublicId, String imageUrl, int displayOrder) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.cloudinaryPublicId = cloudinaryPublicId;
        this.imageUrl = imageUrl;
        this.displayOrder = displayOrder;
        this.isPrimary = false;
        this.moderationStatus = "PENDING";
    }

    void moveTo(int position) {
        displayOrder = position;
    }

    void setPrimary(boolean primary) {
        isPrimary = primary;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Photo photo && cloudinaryPublicId.equals(photo.getCloudinaryPublicId());
    }

    @Override
    public int hashCode() {
        return cloudinaryPublicId.hashCode();
    }
}
