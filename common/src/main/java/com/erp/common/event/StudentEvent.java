package com.erp.common.event;

import java.time.Instant;

public record StudentEvent(
        String eventType,
        Long studentId,
        String tenantId,
        String studentCode,
        String name,
        Instant occurredAt
) {
    public static final String CREATED = "STUDENT_CREATED";
    public static final String UPDATED = "STUDENT_UPDATED";
    public static final String DELETED = "STUDENT_DELETED";

    public static StudentEvent of(String eventType, Long studentId, String tenantId, String studentCode, String name) {
        return new StudentEvent(eventType, studentId, tenantId, studentCode, name, Instant.now());
    }
}
