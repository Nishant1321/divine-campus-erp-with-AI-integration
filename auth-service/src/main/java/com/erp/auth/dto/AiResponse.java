package com.erp.auth.dto;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class AiResponse {
    String feature;
    String answer;
    String model;
    boolean configured;
}
