package com.erp.common.event;

import java.time.Instant;

/**
 * Cross-service audit payload published on RabbitMQ and persisted by auth-service.
 */
public record AuditEvent(
        String action,
        String category,
        String tenantId,
        String actorUsername,
        String actorRole,
        String summary,
        Long entityId,
        Instant occurredAt
) {
    public static final String CATEGORY_AUTH = "AUTH";
    public static final String CATEGORY_TENANT = "TENANT";
    public static final String CATEGORY_USER = "USER";
    public static final String CATEGORY_STUDENT = "STUDENT";
    public static final String CATEGORY_COURSE = "COURSE";

    public static AuditEvent of(
            String action,
            String category,
            String tenantId,
            String actorUsername,
            String actorRole,
            String summary,
            Long entityId) {
        return new AuditEvent(
                action,
                category,
                tenantId,
                actorUsername == null ? "system" : actorUsername,
                actorRole == null ? "SYSTEM" : actorRole,
                summary,
                entityId,
                Instant.now());
    }
}
