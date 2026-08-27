package com.erp.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateTenantRequest {

    @NotBlank
    @Size(max = 150)
    private String tenantName;

    @NotBlank
    @Email
    @Size(max = 150)
    private String email;
}
