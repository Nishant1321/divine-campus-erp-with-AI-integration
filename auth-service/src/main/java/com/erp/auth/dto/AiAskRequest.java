package com.erp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiAskRequest {
    @NotBlank
    @Size(max = 2000)
    private String question;
}
