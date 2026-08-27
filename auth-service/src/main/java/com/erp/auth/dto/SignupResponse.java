package com.erp.auth.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SignupResponse {
    private String message;
    private String username;
    private String role;
    private String tenantId;
    private String tenantName;
}
