package com.erp.auth.repository;

import com.erp.auth.entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TenantRepository extends JpaRepository<Tenant, Long> {
    Optional<Tenant> findByTenantCode(String tenantCode);
    boolean existsByTenantCode(String tenantCode);
    List<Tenant> findByStatusIgnoreCase(String status);

    @Query("""
            select t.status, count(t) from Tenant t
            where upper(t.tenantCode) <> 'PLATFORM'
            group by t.status
            order by t.status
            """)
    List<Object[]> countGroupedByStatusExcludingPlatform();

    @Query("select count(t) from Tenant t where upper(t.tenantCode) <> 'PLATFORM'")
    long countExcludingPlatform();
}
