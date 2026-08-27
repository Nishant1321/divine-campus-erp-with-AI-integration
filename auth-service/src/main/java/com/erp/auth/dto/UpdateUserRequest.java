package com.erp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateUserRequest {

    @NotBlank
    @Size(max = 150)
    private String name;

    @NotBlank
    private String role;

    private Boolean active;

    /** SUPER_ADMIN only — move user to another college */
    private String tenantId;
}
