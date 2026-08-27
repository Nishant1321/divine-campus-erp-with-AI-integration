package com.erp.auth.service;

import com.erp.auth.dto.TenantStatsResponse;
import com.erp.auth.messaging.TenantEventPublisher;
import com.erp.auth.repository.RefreshTokenRepository;
import com.erp.auth.repository.RoleRepository;
import com.erp.auth.repository.TenantRepository;
import com.erp.auth.repository.UserAccountRepository;
import com.erp.common.messaging.AuditEventPublisher;
import com.erp.common.security.JwtTokenProvider;
import com.erp.common.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantStatsServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private TenantEventPublisher tenantEventPublisher;
    @Mock private AuditEventPublisher auditEventPublisher;

    @InjectMocks
    private AuthService authService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void superAdminSeesTenantStatusBreakdown() {
        TenantContext.setRole("SUPER_ADMIN");
        TenantContext.setTenantId("PLATFORM");
        when(tenantRepository.countGroupedByStatusExcludingPlatform()).thenReturn(List.of(
                new Object[]{"ACTIVE", 3L},
                new Object[]{"PENDING", 1L}
        ));
        when(tenantRepository.countExcludingPlatform()).thenReturn(4L);

        TenantStatsResponse stats = authService.tenantStats();
        assertEquals(4L, stats.getTotalTenants());
        assertEquals(3L, stats.getActiveTenants());
        assertEquals(1L, stats.getPendingTenants());
        assertEquals(0L, stats.getRejectedTenants());
        assertEquals(2, stats.getByStatus().size());
    }
}
