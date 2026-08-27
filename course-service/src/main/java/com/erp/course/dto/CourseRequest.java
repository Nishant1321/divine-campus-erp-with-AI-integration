package com.erp.course.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CourseRequest {
    @NotBlank
    @Size(max = 50)
    private String courseCode;

    @NotBlank
    @Size(max = 150)
    private String courseName;

    @NotNull
    @Min(1)
    private Integer duration;

    @NotBlank
    private String status;

    /** SUPER_ADMIN only — target college for this course */
    private String tenantId;
}
