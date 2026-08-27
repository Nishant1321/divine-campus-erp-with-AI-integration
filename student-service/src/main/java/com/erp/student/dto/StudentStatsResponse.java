package com.erp.student.dto;

import lombok.Builder;
import lombok.Value;

import java.util.List;

@Value
@Builder
public class StudentStatsResponse {
    String scope;
    String tenantId;
    long totalStudents;
    List<NamedCount> byTenant;
    List<NamedCount> byCourse;

    @Value
    @Builder
    public static class NamedCount {
        String key;
        String label;
        long count;
    }
}
