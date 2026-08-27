package com.erp.student.service;

import com.erp.common.exception.ApiException;
import com.erp.common.tenant.TenantContext;
import com.erp.student.dto.StudentRequest;
import com.erp.student.entity.Student;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private StudentEventPublisher studentEventPublisher;

    @Mock
    private com.erp.common.messaging.AuditEventPublisher auditEventPublisher;

    @Mock
    private TenantRealtimePublisher realtimePublisher;

    @InjectMocks
    private StudentService studentService;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId("COLLEGE001");
        TenantContext.setRole("TENANT_ADMIN");
        TenantContext.setUsername("admin@collegeA.com");
        TenantContext.setUserId(2L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void findAllReturnsOnlyCurrentTenant() {
        when(studentRepository.findByTenantId("COLLEGE001")).thenReturn(List.of(
                Student.builder().id(1L).tenantId("COLLEGE001").studentCode("A1").name("Rahul").email("r@a.com").build()
        ));

        var result = studentService.findAll(null);
        assertEquals(1, result.size());
        assertEquals("COLLEGE001", result.getFirst().getTenantId());
        verify(studentRepository).findByTenantId("COLLEGE001");
    }

    @Test
    void findByIdRejectsOtherTenantRecord() {
        when(studentRepository.findByIdAndTenantId(99L, "COLLEGE001")).thenReturn(Optional.empty());
        ApiException ex = assertThrows(ApiException.class, () -> studentService.findById(99L, null));
        assertEquals(404, ex.getStatus().value());
    }

    @Test
    void userRoleCannotCreateStudent() {
        TenantContext.setRole("USER");
        StudentRequest request = new StudentRequest();
        request.setStudentCode("X1");
        request.setName("Test");
        request.setEmail("t@a.com");
        assertThrows(ApiException.class, () -> studentService.create(request));
        verify(studentRepository, never()).save(any());
    }

    @Test
    void adminCanCreateStudent() {
        StudentRequest request = new StudentRequest();
        request.setStudentCode("X1");
        request.setName("Test");
        request.setEmail("t@a.com");
        when(studentRepository.existsByTenantIdAndStudentCode("COLLEGE001", "X1")).thenReturn(false);
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> {
            Student s = inv.getArgument(0);
            s.setId(10L);
            return s;
        });

        var created = studentService.create(request);
        assertEquals("COLLEGE001", created.getTenantId());
        assertEquals("X1", created.getStudentCode());
        verify(studentEventPublisher).publish(any());
        verify(realtimePublisher).publishStudent(any());
    }

    @Test
    void tenantBCannotAccessTenantAData() {
        TenantContext.setTenantId("COLLEGE002");
        TenantContext.setRole("TENANT_ADMIN");
        when(studentRepository.findByIdAndTenantId(1L, "COLLEGE002")).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> studentService.findById(1L, null));
        assertEquals(404, ex.getStatus().value());
        verify(studentRepository).findByIdAndTenantId(1L, "COLLEGE002");
        verify(studentRepository, never()).findByIdAndTenantId(1L, "COLLEGE001");
    }
}
