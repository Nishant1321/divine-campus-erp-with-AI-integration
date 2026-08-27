package com.erp.auth.ai;

import com.erp.auth.config.AiProperties;
import com.erp.auth.service.AuditLogService;
import com.erp.auth.service.AuthService;
import com.erp.common.security.Role;
import com.erp.common.tenant.TenantContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds a tenant-scoped JSON context for Gemini. Tenancy is enforced here — never by the model.
 */
@Component
public class CampusContextBuilder {

    private static final Logger log = LoggerFactory.getLogger(CampusContextBuilder.class);

    private final AiProperties properties;
    private final AuthService authService;
    private final AuditLogService auditLogService;
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    public CampusContextBuilder(
            AiProperties properties,
            AuthService authService,
            AuditLogService auditLogService,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.authService = authService;
        this.auditLogService = auditLogService;
        this.restClientBuilder = restClientBuilder;
        this.objectMapper = objectMapper;
    }

    public String buildDashboardContext(HttpServletRequest request) {
        Map<String, Object> ctx = baseIdentity();
        String role = TenantContext.getRole();

        if (Role.SUPER_ADMIN.name().equals(role)) {
            safePut(ctx, "tenantStats", () -> authService.tenantStats());
            safePut(ctx, "studentStats", () -> fetchJson(properties.getStudentServiceUrl() + "/api/students/stats", request));
            safePut(ctx, "courseStats", () -> fetchJson(properties.getCourseServiceUrl() + "/api/courses/stats", request));
            safePut(ctx, "recentAudit", () -> auditLogService.list(null, 25));
        } else {
            safePut(ctx, "studentStats", () -> fetchJson(properties.getStudentServiceUrl() + "/api/students/stats", request));
            safePut(ctx, "courseStats", () -> fetchJson(properties.getCourseServiceUrl() + "/api/courses/stats", request));
            safePut(ctx, "recentAudit", () -> auditLogService.list(null, 25));
        }
        return toJson(ctx);
    }

    public String buildAuditContext(HttpServletRequest request, Integer limit, String tenantFilter) {
        Map<String, Object> ctx = baseIdentity();
        int size = limit == null ? 40 : Math.min(Math.max(limit, 5), 80);
        String filter = normalizeTenantFilter(tenantFilter);
        if (filter != null) {
            ctx.put("tenantFilter", filter);
        }
        safePut(ctx, "auditEvents", () -> auditLogService.list(filter, size));
        return toJson(ctx);
    }

    public String buildAssistantContext(HttpServletRequest request) {
        return buildDashboardContext(request);
    }

    private String normalizeTenantFilter(String tenantFilter) {
        if (tenantFilter == null || tenantFilter.isBlank()) {
            return null;
        }
        if (!Role.SUPER_ADMIN.name().equals(TenantContext.getRole())) {
            // Non-super roles always use JWT tenant via AuditLogService; ignore client filter.
            return null;
        }
        return tenantFilter.trim().toUpperCase();
    }

    private Map<String, Object> baseIdentity() {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("role", TenantContext.getRole());
        ctx.put("tenantId", TenantContext.getTenantId());
        ctx.put("username", TenantContext.getUsername());
        ctx.put("scopeNote", Role.SUPER_ADMIN.name().equals(TenantContext.getRole())
                ? "Platform super admin may see all colleges."
                : "Data is restricted to the caller's tenant only.");
        return ctx;
    }

    private Object fetchJson(String url, HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        return restClientBuilder.build()
                .get()
                .uri(url)
                .headers(h -> {
                    if (auth != null) {
                        h.set("Authorization", auth);
                    }
                })
                .retrieve()
                .body(Object.class);
    }

    private void safePut(Map<String, Object> ctx, String key, SupplierThrowing supplier) {
        try {
            ctx.put(key, supplier.get());
        } catch (Exception ex) {
            log.debug("Context field {} unavailable: {}", key, ex.getMessage());
            ctx.put(key, Map.of("error", "unavailable", "detail", ex.getMessage() == null ? "error" : ex.getMessage()));
        }
    }

    private String toJson(Map<String, Object> ctx) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(ctx);
        } catch (Exception ex) {
            return String.valueOf(ctx);
        }
    }

    @FunctionalInterface
    private interface SupplierThrowing {
        Object get() throws Exception;
    }
}
