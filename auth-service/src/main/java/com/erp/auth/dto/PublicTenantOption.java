package com.erp.auth.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PublicTenantOption {
    private String tenantCode;
    private String tenantName;
}
