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

    boolean existsWithPublicId(String publicId) {
        return count("cloudinaryPublicId", publicId) > 0;
    }
}
