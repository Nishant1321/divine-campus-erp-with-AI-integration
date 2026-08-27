package com.erp.auth.service;

import com.erp.auth.ai.CampusContextBuilder;
import com.erp.auth.ai.GeminiClient;
import com.erp.auth.config.AiProperties;
import com.erp.auth.dto.AiResponse;
import com.erp.common.exception.ApiException;
import com.erp.common.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock private GeminiClient geminiClient;
    @Mock private CampusContextBuilder contextBuilder;
    @Mock private AiProperties aiProperties;
    @Mock private HttpServletRequest httpServletRequest;

    @InjectMocks
    private AiService aiService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void statusReflectsConfiguration() {
        when(aiProperties.isConfigured()).thenReturn(false);
        when(aiProperties.getGeminiModel()).thenReturn("gemini-2.0-flash");
        AiResponse status = aiService.status();
        assertFalse(status.isConfigured());
        assertTrue(status.getAnswer().contains("not configured"));
    }

    @Test
    void askRequiresAuth() {
        assertThrows(ApiException.class, () -> aiService.ask("How many students?", httpServletRequest));
    }

    @Test
    void askUsesGeminiWithContext() {
        TenantContext.setRole("TENANT_ADMIN");
        TenantContext.setTenantId("COLLEGE001");
        when(contextBuilder.buildAssistantContext(any())).thenReturn("{\"totalStudents\":3}");
        when(geminiClient.generate(anyString(), anyString())).thenReturn("You have 3 students.");
        when(aiProperties.getGeminiModel()).thenReturn("gemini-2.0-flash");

        AiResponse response = aiService.ask("How many students?", httpServletRequest);
        assertEquals("assistant", response.getFeature());
        assertEquals("You have 3 students.", response.getAnswer());
        verify(geminiClient).generate(anyString(), anyString());
    }

    @Test
    void insightsAndAuditSummaryDelegateToGemini() {
        TenantContext.setRole("SUPER_ADMIN");
        TenantContext.setTenantId("PLATFORM");
        when(contextBuilder.buildDashboardContext(any())).thenReturn("{\"tenants\":3}");
        when(contextBuilder.buildAuditContext(any(), any(), any())).thenReturn("{\"events\":[]}");
        when(geminiClient.generate(anyString(), anyString())).thenReturn("Brief summary.");
        when(aiProperties.getGeminiModel()).thenReturn("gemini-2.0-flash");

        assertEquals("insights", aiService.insights(httpServletRequest).getFeature());
        assertEquals("audit-summary", aiService.auditSummary(httpServletRequest, "COLLEGE001").getFeature());
        verify(contextBuilder).buildAuditContext(any(), any(), org.mockito.ArgumentMatchers.eq("COLLEGE001"));
    }
}
