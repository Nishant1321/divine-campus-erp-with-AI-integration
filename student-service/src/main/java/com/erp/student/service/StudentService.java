package com.erp.student.service;

import com.erp.common.event.AuditEvent;
import com.erp.common.event.RealtimeUpdate;
import com.erp.common.event.StudentEvent;
import com.erp.common.exception.Exceptions;
import com.erp.common.messaging.AuditEventPublisher;
import com.erp.common.security.Role;
import com.erp.common.tenant.TenantContext;
import com.erp.student.dto.StudentRequest;
import com.erp.student.dto.StudentResponse;
import com.erp.student.dto.StudentStatsResponse;
import com.erp.student.entity.Student;
import com.erp.student.messaging.StudentEventPublisher;
import com.erp.student.repository.StudentRepository;
import com.erp.student.websocket.TenantRealtimePublisher;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class StudentService {

    private static final Logger log = LoggerFactory.getLogger(StudentService.class);

    private final StudentRepository studentRepository;
    private final StudentEventPublisher studentEventPublisher;
    private final AuditEventPublisher auditEventPublisher;
    private final TenantRealtimePublisher realtimePublisher;
    private final Set<String> knownCourses = ConcurrentHashMap.newKeySet();

    @Transactional(readOnly = true)
    public List<StudentResponse> findAll(String requestedTenantId) {
        String tenantId = resolveTenantId(requestedTenantId);
        return studentRepository.findByTenantId(tenantId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public StudentResponse findById(Long id, String requestedTenantId) {
        String tenantId = resolveTenantId(requestedTenantId);
        Student student = studentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> Exceptions.notFound("Student not found"));
        return toResponse(student);
    }

    @Transactional(readOnly = true)
    public StudentStatsResponse stats() {
        String role = TenantContext.getRole();
        if (role == null) {
            throw Exceptions.unauthorized("Authentication required");
        }

        if (Role.SUPER_ADMIN.name().equals(role)) {
            List<StudentStatsResponse.NamedCount> byTenant = studentRepository.countGroupedByTenant().stream()
                    .map(row -> StudentStatsResponse.NamedCount.builder()
                            .key(String.valueOf(row[0]))
                            .label(String.valueOf(row[0]))
                            .count(((Number) row[1]).longValue())
                            .build())
                    .toList();
            long total = byTenant.stream().mapToLong(StudentStatsResponse.NamedCount::getCount).sum();
            return StudentStatsResponse.builder()
                    .scope("PLATFORM")
                    .tenantId(null)
                    .totalStudents(total)
                    .byTenant(byTenant)
                    .byCourse(List.of())
                    .build();
        }

        String tenantId = requireTenant();
        List<StudentStatsResponse.NamedCount> byCourse = studentRepository.countGroupedByCourse(tenantId).stream()
                .map(row -> {
                    Object courseId = row[0];
                    String key = courseId == null ? "UNASSIGNED" : String.valueOf(courseId);
                    String label = courseId == null ? "Unassigned" : "Course #" + courseId;
                    return StudentStatsResponse.NamedCount.builder()
                            .key(key)
                            .label(label)
                            .count(((Number) row[1]).longValue())
                            .build();
                })
                .toList();
        return StudentStatsResponse.builder()
                .scope("TENANT")
                .tenantId(tenantId)
                .totalStudents(studentRepository.countByTenantId(tenantId))
                .byTenant(List.of())
                .byCourse(byCourse)
                .build();
    }

    @Transactional
    public StudentResponse create(StudentRequest request) {
        requireWriteRole();
        String tenantId = resolveTenantId(request.getTenantId());

        if (studentRepository.existsByTenantIdAndStudentCode(tenantId, request.getStudentCode())) {
            throw Exceptions.conflict("Student code already exists for this tenant");
        }

        validateCourse(tenantId, request.getCourseId());

        Student student = studentRepository.save(Student.builder()
                .tenantId(tenantId)
                .studentCode(request.getStudentCode())
                .name(request.getName())
                .email(request.getEmail())
                .mobile(request.getMobile())
                .courseId(request.getCourseId())
                .build());

        StudentResponse response = toResponse(student);
        afterCommit(() -> {
            studentEventPublisher.publish(StudentEvent.of(
                    StudentEvent.CREATED, student.getId(), tenantId, student.getStudentCode(), student.getName()));
            auditEventPublisher.publish(AuditEvent.of(
                    StudentEvent.CREATED, AuditEvent.CATEGORY_STUDENT, tenantId,
                    actorUsername(), actorRole(),
                    "Student created: " + student.getStudentCode() + " (" + student.getName() + ")",
                    student.getId()));
            pushStudent(StudentEvent.CREATED, response);
        });
        log.info("Created student id={} tenant={}", student.getId(), tenantId);
        return response;
    }

    @Transactional
    public StudentResponse update(Long id, StudentRequest request) {
        requireWriteRole();
        String tenantId = resolveTenantId(request.getTenantId());

        Student student = studentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> Exceptions.notFound("Student not found"));

        if (studentRepository.existsByTenantIdAndStudentCodeAndIdNot(tenantId, request.getStudentCode(), id)) {
            throw Exceptions.conflict("Student code already exists for this tenant");
        }

        validateCourse(tenantId, request.getCourseId());

        student.setStudentCode(request.getStudentCode());
        student.setName(request.getName());
        student.setEmail(request.getEmail());
        student.setMobile(request.getMobile());
        student.setCourseId(request.getCourseId());

        StudentResponse response = toResponse(studentRepository.save(student));
        afterCommit(() -> {
            studentEventPublisher.publish(StudentEvent.of(
                    StudentEvent.UPDATED, student.getId(), tenantId, student.getStudentCode(), student.getName()));
            auditEventPublisher.publish(AuditEvent.of(
                    StudentEvent.UPDATED, AuditEvent.CATEGORY_STUDENT, tenantId,
                    actorUsername(), actorRole(),
                    "Student updated: " + student.getStudentCode() + " (" + student.getName() + ")",
                    student.getId()));
            pushStudent(StudentEvent.UPDATED, response);
        });
        return response;
    }

    @Transactional
    public void delete(Long id, String requestedTenantId) {
        requireWriteRole();
        String tenantId = resolveTenantId(requestedTenantId);
        Student student = studentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> Exceptions.notFound("Student not found"));
        String code = student.getStudentCode();
        String name = student.getName();
        studentRepository.delete(student);
        afterCommit(() -> {
            studentEventPublisher.publish(StudentEvent.of(StudentEvent.DELETED, id, tenantId, code, name));
            auditEventPublisher.publish(AuditEvent.of(
                    StudentEvent.DELETED, AuditEvent.CATEGORY_STUDENT, tenantId,
                    actorUsername(), actorRole(),
                    "Student deleted: " + code + " (" + name + ")", id));
            Map<String, Object> data = new HashMap<>();
            data.put("studentCode", code);
            data.put("name", name);
            realtimePublisher.publishStudent(RealtimeUpdate.student(StudentEvent.DELETED, tenantId, id, data));
        });
        log.info("Deleted student id={} tenant={}", id, tenantId);
    }

    public void rememberCourse(String tenantId, Long courseId) {
        if (tenantId != null && courseId != null) {
            knownCourses.add(tenantId + ":" + courseId);
        }
    }

    public void forgetCourse(String tenantId, Long courseId) {
        if (tenantId != null && courseId != null) {
            knownCourses.remove(tenantId + ":" + courseId);
        }
    }

    private void pushStudent(String action, StudentResponse student) {
        Map<String, Object> data = new HashMap<>();
        data.put("studentCode", student.getStudentCode());
        data.put("name", student.getName());
        data.put("email", student.getEmail());
        data.put("mobile", student.getMobile() == null ? "" : student.getMobile());
        data.put("courseId", student.getCourseId() == null ? "" : student.getCourseId());
        realtimePublisher.publishStudent(RealtimeUpdate.student(action, student.getTenantId(), student.getId(), data));
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    private void validateCourse(String tenantId, Long courseId) {
        if (courseId == null) {
            return;
        }
        String key = tenantId + ":" + courseId;
        if (!knownCourses.isEmpty() && !knownCourses.contains(key)) {
            log.debug("Course {} not in local cache for tenant {}", courseId, tenantId);
        }
    }

    private String resolveTenantId(String requestedTenantId) {
        String role = TenantContext.getRole();
        if (Role.SUPER_ADMIN.name().equals(role)) {
            if (requestedTenantId == null || requestedTenantId.isBlank()) {
                throw Exceptions.badRequest("tenantId is required for SUPER_ADMIN");
            }
            String tenantId = requestedTenantId.trim().toUpperCase();
            if ("PLATFORM".equals(tenantId)) {
                throw Exceptions.badRequest("Cannot manage students under PLATFORM");
            }
            return tenantId;
        }
        return requireTenant();
    }

    private String requireTenant() {
        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            throw Exceptions.unauthorized("Tenant context missing");
        }
        return tenantId;
    }

    private void requireWriteRole() {
        String role = TenantContext.getRole();
        if (!Role.SUPER_ADMIN.name().equals(role) && !Role.TENANT_ADMIN.name().equals(role)) {
            throw Exceptions.forbidden("USER role cannot modify students");
        }
    }

    private static String actorUsername() {
        String username = TenantContext.getUsername();
        return username == null || username.isBlank() ? "system" : username;
    }

    private static String actorRole() {
        String role = TenantContext.getRole();
        return role == null || role.isBlank() ? "SYSTEM" : role;
    }

    private StudentResponse toResponse(Student student) {
        return StudentResponse.builder()
                .id(student.getId())
                .tenantId(student.getTenantId())
                .studentCode(student.getStudentCode())
                .name(student.getName())
                .email(student.getEmail())
                .mobile(student.getMobile())
                .courseId(student.getCourseId())
                .createdAt(student.getCreatedAt())
                .updatedAt(student.getUpdatedAt())
                .build();
    }
}
