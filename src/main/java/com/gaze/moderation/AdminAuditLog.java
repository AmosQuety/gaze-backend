package com.gaze.moderation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnTransformer;
import org.hibernate.annotations.CreationTimestamp;

/** One admin action. The database refuses to change or delete these rows. */
@Entity
@Table(name = "admin_audit_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAuditLog {

    @Id
    private UUID id;

    private UUID adminUserId;

    private String action;

    private String entityType;

    private UUID entityId;

    @Column(columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String metadata;

    @CreationTimestamp
    private Instant createdAt;

    AdminAuditLog(UUID adminUserId, String action, String entityType, UUID entityId, String metadata) {
        this.id = UUID.randomUUID();
        this.adminUserId = adminUserId;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.metadata = metadata;
    }
}
