package com.erp.student.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StudentRequest {
    @NotBlank
    @Size(max = 50)
    private String studentCode;

    @NotBlank
    @Size(max = 150)
    private String name;

    @NotBlank
    @Email
    private String email;

    @Size(max = 20)
    private String mobile;

    private Long courseId;

    /** SUPER_ADMIN only — target college for this student */
    private String tenantId;
}
