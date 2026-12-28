package com.gaze.photo;

import com.gaze.account.AccountService;
import com.gaze.account.User;
import com.gaze.moderation.AdminAudit;
import com.gaze.shared.error.ApiException;
import com.gaze.shared.error.ErrorCode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Photo review: Cloudinary's automatic check first, then a moderator's decision, which is always final. */
@ApplicationScoped
public class PhotoReviewStore {

    /** The most photos one page of the review queue shows. */
    static final int PAGE_SIZE = 50;

    @Inject
    AccountService accounts;

    @Inject
    PhotoRepository photos;

    @Inject
    AutomaticCheckRepository automaticChecks;

    @Inject
    AdminAudit audit;

    @Inject
    Cloudinary cloudinary;

    @Transactional
    public ReviewAccessResponse access() {
        return new ReviewAccessResponse(
                accounts.findCurrentUser().map(User::canReviewPhotos).orElse(false));
    }

    @Transactional
    public List<PhotoReviewResponse> listForReview(String moderationStatus) {
        accounts.requirePhotoReviewer();
        return photos.listForReview(moderationStatus, PAGE_SIZE).stream()
                .map(PhotoReviewResponse::from)
                .toList();
    }

    @Transactional
    public PhotoReviewResponse review(UUID photoId, String decision) {
        User moderator = accounts.requirePhotoReviewer();
        Photo photo = photos.findByIdOptional(photoId)
                .orElseThrow(() -> new ApiException(ErrorCode.PHOTO_NOT_FOUND, "Photo not found"));
        Map<String, String> details = new LinkedHashMap<>();
        details.put("previousStatus", photo.getModerationStatus());
        details.put("automaticCheck", photo.getAutomaticCheck() == null ? "NONE" : photo.getAutomaticCheck());
        details.put("ownerId", photo.getUserId().toString());
        photo.review(decision, Instant.now());
        audit.record(moderator.getId(), "PHOTO_" + decision, "PHOTO", photo.getId(), details);
        return PhotoReviewResponse.from(photo);
    }

    /**
     * Applies Cloudinary's result to the photo, or keeps it until the app confirms the upload. Ids outside Gaze's own
     * folder are ignored, so a notification about another file in the account changes nothing.
     */
    @Transactional
    public void recordAutomaticCheck(String publicId, String result, Instant at) {
        if (!cloudinary.isGazePhoto(publicId)) {
            return;
        }
        photos.lockPublicId(publicId);
        photos.findByPublicId(publicId)
                .ifPresentOrElse(
                        photo -> photo.applyAutomaticCheck(result), () -> automaticChecks.keep(publicId, result, at));
    }
}
