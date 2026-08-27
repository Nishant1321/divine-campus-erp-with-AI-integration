package com.erp.common.event;

import java.time.Instant;
import java.util.Map;

/**
 * Lightweight payload pushed over WebSocket/STOMP to tenant subscribers.
 */
public record RealtimeUpdate(
        String entity,
        String action,
        String tenantId,
        Long entityId,
        Instant occurredAt,
        Map<String, Object> data
) {
    public static final String ENTITY_STUDENT = "STUDENT";
    public static final String ENTITY_COURSE = "COURSE";
    public static final String ENTITY_ACTIVITY = "ACTIVITY";

    public static RealtimeUpdate student(String action, String tenantId, Long id, Map<String, Object> data) {
        return new RealtimeUpdate(ENTITY_STUDENT, action, tenantId, id, Instant.now(), data);
    }

    public static RealtimeUpdate course(String action, String tenantId, Long id, Map<String, Object> data) {
        return new RealtimeUpdate(ENTITY_COURSE, action, tenantId, id, Instant.now(), data);
    }

    public static RealtimeUpdate activity(String action, String tenantId, Long id, Map<String, Object> data) {
        return new RealtimeUpdate(ENTITY_ACTIVITY, action, tenantId, id, Instant.now(), data);
    }
}
