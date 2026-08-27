package com.erp.course.service;

import com.erp.common.exception.ApiException;
import com.erp.common.tenant.TenantContext;
import com.erp.course.dto.CourseRequest;
import com.erp.course.entity.Course;
import com.erp.course.messaging.CourseEventPublisher;
import com.erp.course.repository.CourseRepository;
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
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private CourseEventPublisher courseEventPublisher;

    @Mock
    private com.erp.common.messaging.AuditEventPublisher auditEventPublisher;

    @InjectMocks
    private CourseService courseService;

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
    void tenantAOnlySeesOwnCourses() {
        when(courseRepository.findByTenantId("COLLEGE001")).thenReturn(List.of(
                Course.builder().id(1L).tenantId("COLLEGE001").courseCode("CS101")
                        .courseName("CS").duration(48).status("ACTIVE").build()
        ));

        var result = courseService.findAll(null);
        assertEquals(1, result.size());
        assertEquals("COLLEGE001", result.getFirst().getTenantId());
        verify(courseRepository, never()).findByTenantId("COLLEGE002");
    }

    @Test
    void tenantACannotReadTenantBCourseById() {
        when(courseRepository.findByIdAndTenantId(99L, "COLLEGE001")).thenReturn(Optional.empty());
        ApiException ex = assertThrows(ApiException.class, () -> courseService.findById(99L, null));
        assertEquals(404, ex.getStatus().value());
    }

    @Test
    void userCannotCreateCourse() {
        TenantContext.setRole("USER");
        CourseRequest request = new CourseRequest();
        request.setCourseCode("X");
        request.setCourseName("X");
        request.setDuration(12);
        request.setStatus("ACTIVE");
        assertThrows(ApiException.class, () -> courseService.create(request));
        verify(courseRepository, never()).save(any());
    }

    @Test
    void adminCanCreateCourse() {
        CourseRequest request = new CourseRequest();
        request.setCourseCode("CS999");
        request.setCourseName("Advanced CS");
        request.setDuration(24);
        request.setStatus("ACTIVE");

        when(courseRepository.existsByTenantIdAndCourseCode("COLLEGE001", "CS999")).thenReturn(false);
        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> {
            Course c = inv.getArgument(0);
            c.setId(5L);
            return c;
        });

        var created = courseService.create(request);
        assertEquals("COLLEGE001", created.getTenantId());
        assertEquals("CS999", created.getCourseCode());
        verify(courseEventPublisher).publish(any());
    }
}
