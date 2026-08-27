package com.erp.student.service;

import com.erp.common.messaging.AuditEventPublisher;
import com.erp.common.tenant.TenantContext;
import com.erp.student.dto.StudentStatsResponse;
import com.erp.student.messaging.StudentEventPublisher;
import com.erp.student.repository.StudentRepository;
import com.erp.student.websocket.TenantRealtimePublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentStatsServiceTest {

    @Mock private StudentRepository studentRepository;
    @Mock private StudentEventPublisher studentEventPublisher;
    @Mock private AuditEventPublisher auditEventPublisher;
    @Mock private TenantRealtimePublisher realtimePublisher;

    @InjectMocks
    private StudentService studentService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId("COLLEGE001");
        TenantContext.setRole("TENANT_ADMIN");
        TenantContext.setUsername("admin@collegeA.com");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void tenantAdminGetsStudentsByCourse() {
        when(studentRepository.countByTenantId("COLLEGE001")).thenReturn(5L);
        when(studentRepository.countGroupedByCourse("COLLEGE001")).thenReturn(List.of(
                new Object[]{10L, 3L},
                new Object[]{null, 2L}
        ));

        StudentStatsResponse stats = studentService.stats();
        assertEquals("TENANT", stats.getScope());
        assertEquals(5L, stats.getTotalStudents());
        assertEquals(2, stats.getByCourse().size());
        assertEquals("UNASSIGNED", stats.getByCourse().get(1).getKey());
    }

    @Test
    void superAdminGetsStudentsByTenant() {
        TenantContext.setRole("SUPER_ADMIN");
        TenantContext.setTenantId("PLATFORM");
        when(studentRepository.countGroupedByTenant()).thenReturn(List.of(
                new Object[]{"COLLEGE001", 4L},
                new Object[]{"COLLEGE002", 2L}
        ));

        StudentStatsResponse stats = studentService.stats();
        assertEquals("PLATFORM", stats.getScope());
        assertEquals(6L, stats.getTotalStudents());
        assertEquals(2, stats.getByTenant().size());
    }
}
