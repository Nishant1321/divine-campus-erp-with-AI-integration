package com.erp.auth.controller;

import com.erp.auth.dto.AiAskRequest;
import com.erp.auth.dto.AiResponse;
import com.erp.auth.service.AiService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @GetMapping("/status")
    public ResponseEntity<AiResponse> status() {
        return ResponseEntity.ok(aiService.status());
    }

    @PostMapping("/ask")
    public ResponseEntity<AiResponse> ask(@Valid @RequestBody AiAskRequest request, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(aiService.ask(request.getQuestion(), httpRequest));
    }

    @PostMapping("/insights")
    public ResponseEntity<AiResponse> insights(HttpServletRequest httpRequest) {
        return ResponseEntity.ok(aiService.insights(httpRequest));
    }

    @PostMapping("/audit-summary")
    public ResponseEntity<AiResponse> auditSummary(
            @RequestParam(required = false) String tenantId,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(aiService.auditSummary(httpRequest, tenantId));
    }
}
