package com.erp.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SignupUserRequest {

    @NotBlank
    @Size(max = 50)
    private String tenantCode;

    @NotBlank
    @Size(max = 150)
    private String name;

    @NotBlank
    @Email
    private String username;

    @NotBlank
    @Size(min = 6, max = 100)
    private String password;
}
