package com.gaze.account;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class UserRepository implements PanacheRepositoryBase<User, UUID> {

    Optional<User> findByAuthhubId(String authhubUserId) {
        return find("authhubUserId", authhubUserId).firstResultOptional();
    }

    /** Safe when two first requests arrive together: the database keeps one row and the other insert does nothing. */
    void insertIfAbsent(String authhubUserId, String email) {
        getEntityManager()
                .createNativeQuery("""
                        INSERT INTO users (id, authhub_user_id, email) VALUES (:id, :authhubUserId, :email)
                        ON CONFLICT (authhub_user_id) DO NOTHING""")
                .setParameter("id", UUID.randomUUID())
                .setParameter("authhubUserId", authhubUserId)
                .setParameter("email", email)
                .executeUpdate();
    }
}
