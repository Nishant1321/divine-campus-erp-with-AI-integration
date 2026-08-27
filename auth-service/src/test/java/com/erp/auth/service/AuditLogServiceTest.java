package com.erp.auth.service;

import com.erp.auth.entity.AuditLog;
import com.erp.auth.repository.AuditLogRepository;
import com.erp.common.event.AuditEvent;
import com.erp.common.exception.ApiException;
import com.erp.common.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditLogService auditLogService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void persistStoresNormalizedTenant() {
        when(auditLogRepository.save(any())).thenAnswer(inv -> {
            AuditLog log = inv.getArgument(0);
            log.setId(9L);
            return log;
        });

        auditLogService.persist(AuditEvent.of(
                "STUDENT_CREATED", AuditEvent.CATEGORY_STUDENT, "college001",
                "admin@collegeA.com", "TENANT_ADMIN", "Student created: S1", 3L));

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        assertEquals("COLLEGE001", captor.getValue().getTenantId());
        assertEquals("STUDENT_CREATED", captor.getValue().getAction());
    }

    @Test
    void tenantAdminSeesOnlyOwnTenant() {
        TenantContext.setRole("TENANT_ADMIN");
        TenantContext.setTenantId("COLLEGE001");
        when(auditLogRepository.findByTenantIdOrderByOccurredAtDesc(eq("COLLEGE001"), any(Pageable.class)))
                .thenReturn(List.of(AuditLog.builder()
                        .id(1L)
                        .action("USER_CREATED")
                        .category("USER")
                        .tenantId("COLLEGE001")
                        .actorUsername("admin@collegeA.com")
                        .actorRole("TENANT_ADMIN")
                        .summary("User created")
                        .occurredAt(Instant.now())
                        .build()));

        var result = auditLogService.list(null, 20);
        assertEquals(1, result.size());
        assertEquals("COLLEGE001", result.get(0).getTenantId());
    }

    @Test
    void userCannotListWithoutAuth() {
        assertThrows(ApiException.class, () -> auditLogService.list(null, 10));
    }
}
