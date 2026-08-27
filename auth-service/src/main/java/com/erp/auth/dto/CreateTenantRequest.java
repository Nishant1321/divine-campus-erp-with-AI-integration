package com.erp.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateTenantRequest {
    @NotBlank
    @Size(max = 50)
    private String tenantCode;

    @NotBlank
    @Size(max = 150)
    private String tenantName;

    @NotBlank
    @Email
    private String email;

    @Email
    @Size(max = 150)
    private String adminUsername;

    @Size(max = 150)
    private String adminName;

    @Size(min = 6, max = 100)
    private String adminPassword;
}
