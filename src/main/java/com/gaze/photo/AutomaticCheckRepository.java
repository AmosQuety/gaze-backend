package com.gaze.photo;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.Optional;

@ApplicationScoped
class AutomaticCheckRepository implements PanacheRepositoryBase<AutomaticCheck, String> {

    void keep(String publicId, String result, Instant at) {
        findByIdOptional(publicId)
                .ifPresentOrElse(
                        check -> check.update(result, at), () -> persist(new AutomaticCheck(publicId, result, at)));
    }

    /** The waiting result for this upload, removed so it is applied once. */
    Optional<String> takeResult(String publicId) {
        Optional<AutomaticCheck> check = findByIdOptional(publicId);
        check.ifPresent(this::delete);
        return check.map(AutomaticCheck::getResult);
    }
}
