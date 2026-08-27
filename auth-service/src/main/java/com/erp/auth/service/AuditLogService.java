package com.erp.auth.service;

import com.erp.auth.dto.AuditLogResponse;
import com.erp.auth.entity.AuditLog;
import com.erp.auth.repository.AuditLogRepository;
import com.erp.common.event.AuditEvent;
import com.erp.common.exception.Exceptions;
import com.erp.common.security.Role;
import com.erp.common.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);
    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 200;

    private final AuditLogRepository auditLogRepository;

    @Transactional
    public void persist(AuditEvent event) {
        if (event == null || event.tenantId() == null || event.tenantId().isBlank()) {
            return;
        }
        AuditLog saved = auditLogRepository.save(AuditLog.builder()
                .action(safe(event.action(), 80))
                .category(safe(event.category(), 40))
                .tenantId(event.tenantId().trim().toUpperCase())
                .actorUsername(safe(event.actorUsername(), 150))
                .actorRole(safe(event.actorRole(), 30))
                .summary(safe(event.summary(), 500))
                .entityId(event.entityId())
                .occurredAt(event.occurredAt() == null ? java.time.Instant.now() : event.occurredAt())
                .build());
        log.debug("Persisted audit id={} action={} tenant={}", saved.getId(), saved.getAction(), saved.getTenantId());
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> list(String requestedTenantId, Integer limit) {
        String role = TenantContext.getRole();
        if (role == null) {
            throw Exceptions.unauthorized("Authentication required");
        }

        int pageSize = limit == null ? DEFAULT_LIMIT : Math.min(Math.max(limit, 1), MAX_LIMIT);
        PageRequest page = PageRequest.of(0, pageSize);

        if (Role.SUPER_ADMIN.name().equals(role)) {
            if (requestedTenantId != null && !requestedTenantId.isBlank()) {
                String tenantId = requestedTenantId.trim().toUpperCase();
                return auditLogRepository.findByTenantIdOrderByOccurredAtDesc(tenantId, page).stream()
                        .map(this::toResponse)
                        .toList();
            }
            return auditLogRepository.findAllByOrderByOccurredAtDesc(page).stream()
                    .map(this::toResponse)
                    .toList();
        }

        if (Role.TENANT_ADMIN.name().equals(role) || Role.USER.name().equals(role)) {
            String tenantId = TenantContext.getTenantId();
            if (tenantId == null || tenantId.isBlank()) {
                throw Exceptions.unauthorized("Tenant context missing");
            }
            return auditLogRepository.findByTenantIdOrderByOccurredAtDesc(tenantId, page).stream()
                    .map(this::toResponse)
                    .toList();
        }

        throw Exceptions.forbidden("Insufficient permissions");
    }

    private AuditLogResponse toResponse(AuditLog logEntity) {
        return AuditLogResponse.builder()
                .id(logEntity.getId())
                .action(logEntity.getAction())
                .category(logEntity.getCategory())
                .tenantId(logEntity.getTenantId())
                .actorUsername(logEntity.getActorUsername())
                .actorRole(logEntity.getActorRole())
                .summary(logEntity.getSummary())
                .entityId(logEntity.getEntityId())
                .occurredAt(logEntity.getOccurredAt())
                .build();
    }

    private static String safe(String value, int max) {
        String v = value == null || value.isBlank() ? "-" : value.trim();
        return v.length() <= max ? v : v.substring(0, max);
    }
}
