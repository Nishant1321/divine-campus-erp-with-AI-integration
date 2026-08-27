package com.erp.auth.repository;

import com.erp.auth.entity.AuditLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByTenantIdOrderByOccurredAtDesc(String tenantId, Pageable pageable);

    List<AuditLog> findAllByOrderByOccurredAtDesc(Pageable pageable);
}
