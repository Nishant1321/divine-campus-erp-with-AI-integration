package com.erp.auth.dto;

import lombok.Builder;
import lombok.Value;

import java.util.List;

@Value
@Builder
public class TenantStatsResponse {
    long totalTenants;
    long activeTenants;
    long pendingTenants;
    long rejectedTenants;
    List<StatusCount> byStatus;

    @Value
    @Builder
    public static class StatusCount {
        String status;
        long count;
    }
}
