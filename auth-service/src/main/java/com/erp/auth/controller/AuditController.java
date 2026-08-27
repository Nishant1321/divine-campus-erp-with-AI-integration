package com.erp.auth.controller;

import com.erp.auth.dto.AuditLogResponse;
import com.erp.auth.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<List<AuditLogResponse>> list(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) Integer limit) {
        return ResponseEntity.ok(auditLogService.list(tenantId, limit));
    }
}
