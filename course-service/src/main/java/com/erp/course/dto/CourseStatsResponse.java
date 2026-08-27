package com.erp.course.dto;

import lombok.Builder;
import lombok.Value;

import java.util.List;

@Value
@Builder
public class CourseStatsResponse {
    String scope;
    String tenantId;
    long totalCourses;
    List<NamedCount> byStatus;
    List<NamedCount> byTenant;

    @Value
    @Builder
    public static class NamedCount {
        String key;
        String label;
        long count;
    }
}
