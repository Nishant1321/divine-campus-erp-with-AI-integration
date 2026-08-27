package com.erp.course.repository;

import com.erp.course.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {
    List<Course> findByTenantId(String tenantId);
    Optional<Course> findByIdAndTenantId(Long id, String tenantId);
    boolean existsByTenantIdAndCourseCode(String tenantId, String courseCode);
    boolean existsByTenantIdAndCourseCodeAndIdNot(String tenantId, String courseCode, Long id);

    long countByTenantId(String tenantId);

    @Query("select c.tenantId, count(c) from Course c group by c.tenantId order by c.tenantId")
    List<Object[]> countGroupedByTenant();

    @Query("""
            select c.status, count(c) from Course c
            where c.tenantId = :tenantId
            group by c.status
            order by c.status
            """)
    List<Object[]> countGroupedByStatus(@Param("tenantId") String tenantId);
}
