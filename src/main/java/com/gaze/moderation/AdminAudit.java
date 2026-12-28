package com.gaze.moderation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Records admin actions. Call it inside the transaction that makes the change, so both are saved or neither is. */
@ApplicationScoped
public class AdminAudit implements PanacheRepositoryBase<AdminAuditLog, UUID> {

    @Inject
    ObjectMapper json;

    @Transactional(Transactional.TxType.MANDATORY)
    public void record(UUID adminUserId, String action, String entityType, UUID entityId, Map<String, ?> details) {
        try {
            persist(new AdminAuditLog(adminUserId, action, entityType, entityId, json.writeValueAsString(details)));
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException("Audit details must be plain values", impossible);
        }
    }

    public List<AdminAuditLog> listFor(String entityType, UUID entityId) {
        return list("entityType = ?1 AND entityId = ?2 ORDER BY createdAt", entityType, entityId);
    }
}
