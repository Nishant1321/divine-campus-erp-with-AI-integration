package com.erp.auth.dto;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

@Value
@Builder
public class AuditLogResponse {
    Long id;
    String action;
    String category;
    String tenantId;
    String actorUsername;
    String actorRole;
    String summary;
    Long entityId;
    Instant occurredAt;
}
