package com.erp.auth.controller;

import com.erp.auth.dto.CreateTenantRequest;
import com.erp.auth.dto.TenantResponse;
import com.erp.auth.dto.TenantStatsResponse;
import com.erp.auth.dto.UpdateTenantRequest;
import com.erp.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tenants")
@RequiredArgsConstructor
public class TenantController {

    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<TenantResponse>> list() {
        return ResponseEntity.ok(authService.listTenants());
    }

    @GetMapping("/stats")
    public ResponseEntity<TenantStatsResponse> stats() {
        return ResponseEntity.ok(authService.tenantStats());
    }

    @PostMapping
    public ResponseEntity<TenantResponse> create(@Valid @RequestBody CreateTenantRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.createTenant(request));
    }

    @PutMapping("/{tenantCode}")
    public ResponseEntity<TenantResponse> update(
            @PathVariable String tenantCode,
            @Valid @RequestBody UpdateTenantRequest request) {
        return ResponseEntity.ok(authService.updateTenant(tenantCode, request));
    }

    @PostMapping("/{tenantCode}/verify")
    public ResponseEntity<TenantResponse> verify(@PathVariable String tenantCode) {
        return ResponseEntity.ok(authService.verifyTenant(tenantCode));
    }

    @PostMapping("/{tenantCode}/reject")
    public ResponseEntity<TenantResponse> reject(@PathVariable String tenantCode) {
        return ResponseEntity.ok(authService.rejectTenant(tenantCode));
    }

    @PatchMapping("/{tenantCode}/status")
    public ResponseEntity<TenantResponse> updateStatus(
            @PathVariable String tenantCode,
            @RequestBody Map<String, String> body) {
        String status = body.get("status");
        if (status == null || status.isBlank()) {
            throw com.erp.common.exception.Exceptions.badRequest("status is required");
        }
        return ResponseEntity.ok(authService.updateTenantStatus(tenantCode, status));
    }

    @DeleteMapping("/{tenantCode}")
    public ResponseEntity<Void> delete(@PathVariable String tenantCode) {
        authService.deleteTenant(tenantCode);
        return ResponseEntity.noContent().build();
    }
}
