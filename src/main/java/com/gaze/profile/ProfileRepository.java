package com.gaze.profile;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class ProfileRepository implements PanacheRepositoryBase<Profile, UUID> {

    Optional<Profile> findByUserId(UUID userId) {
        return find("userId", userId).firstResultOptional();
    }

    /** Creates an empty profile when there is none, then locks it so two saves cannot overwrite each other. */
    Profile lockOrCreate(UUID userId) {
        getEntityManager()
                .createNativeQuery("""
                        INSERT INTO profiles (id, user_id) VALUES (:id, :userId)
                        ON CONFLICT (user_id) DO NOTHING""")
                .setParameter("id", UUID.randomUUID())
                .setParameter("userId", userId)
                .executeUpdate();
        return find("userId", userId).withLock(LockModeType.PESSIMISTIC_WRITE).singleResult();
    }
}
