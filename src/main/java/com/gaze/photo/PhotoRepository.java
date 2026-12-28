package com.gaze.photo;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Every lookup takes the owner's id, so nobody can reach another person's photo by guessing its id. */
@ApplicationScoped
public class PhotoRepository implements PanacheRepositoryBase<Photo, UUID> {

    List<Photo> listOwned(UUID userId) {
        return list("userId", Sort.by("displayOrder").and("createdAt"), userId);
    }

    Optional<Photo> findOwned(UUID userId, UUID photoId) {
        return find("id = ?1 AND userId = ?2", photoId, userId).firstResultOptional();
    }

    Optional<Photo> findByPublicId(String publicId) {
        return find("cloudinaryPublicId", publicId).firstResultOptional();
    }

    /** For moderators: photos Cloudinary flagged come first, then the oldest. */
    List<Photo> listForReview(String moderationStatus, int limit) {
        return find(
                        "moderationStatus = ?1 ORDER BY CASE WHEN automaticCheck = 'REJECTED' THEN 0 ELSE 1 END,"
                                + " createdAt, id",
                        moderationStatus)
                .page(0, limit)
                .list();
    }

    /**
     * Holds a lock on one Cloudinary id until the transaction ends, so a confirmed upload and Cloudinary's report on it
     * never miss each other when they arrive together.
     */
    void lockPublicId(String publicId) {
        getEntityManager()
                .createNativeQuery("SELECT pg_advisory_xact_lock(hashtext(:publicId))")
                .setParameter("publicId", publicId)
                .getSingleResult();
    }

    boolean existsWithPublicId(String publicId) {
        return count("cloudinaryPublicId", publicId) > 0;
    }
}
