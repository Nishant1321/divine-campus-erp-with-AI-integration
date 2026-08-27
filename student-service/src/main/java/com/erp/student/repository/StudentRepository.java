package com.erp.student.repository;

import com.erp.student.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    List<Student> findByTenantId(String tenantId);
    Optional<Student> findByIdAndTenantId(Long id, String tenantId);
    boolean existsByTenantIdAndStudentCode(String tenantId, String studentCode);
    boolean existsByTenantIdAndStudentCodeAndIdNot(String tenantId, String studentCode, Long id);

    long countByTenantId(String tenantId);

    @Query("select s.tenantId, count(s) from Student s group by s.tenantId order by s.tenantId")
    List<Object[]> countGroupedByTenant();

    @Query("""
            select s.courseId, count(s) from Student s
            where s.tenantId = :tenantId
            group by s.courseId
            order by count(s) desc
            """)
    List<Object[]> countGroupedByCourse(@Param("tenantId") String tenantId);
}
