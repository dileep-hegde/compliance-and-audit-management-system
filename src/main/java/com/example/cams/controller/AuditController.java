package com.example.cams.controller;

import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.AuditType;
import com.example.cams.dto.audit.AuditDetailsResponse;
import com.example.cams.dto.audit.AuditSummaryResponse;
import com.example.cams.dto.audit.CreateExternalAuditRequest;
import com.example.cams.dto.audit.CreateUserGeneratedAuditRequest;
import com.example.cams.dto.audit.ReturnAuditRequest;
import com.example.cams.dto.policy.PolicyResponse;
import com.example.cams.service.AuditService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audits")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @PostMapping("/user-generated")
    public ResponseEntity<AuditSummaryResponse> createUserGenerated(
            @Valid @RequestBody CreateUserGeneratedAuditRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auditService.createUserGenerated(body));
    }

    @PostMapping("/external")
    public ResponseEntity<AuditSummaryResponse> createExternal(
            @Valid @RequestBody CreateExternalAuditRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auditService.createExternal(body));
    }

    @GetMapping
    public Page<AuditSummaryResponse> list(
            @RequestParam(required = false) AuditStatus status,
            @RequestParam(required = false) AuditType auditType,
            @RequestParam(required = false) String search,
            Pageable pageable) {
        return auditService.search(status, auditType, search, pageable);
    }

    @GetMapping("/{id}")
    public AuditDetailsResponse get(@PathVariable Long id) {
        return auditService.get(id);
    }

    @GetMapping("/{id}/policies/{policyId}")
    public PolicyResponse getPolicy(@PathVariable Long id, @PathVariable Long policyId) {
        return auditService.getPolicyForAudit(id, policyId);
    }

    @PostMapping("/{id}/submit-for-review")
    public AuditSummaryResponse submitForReview(@PathVariable Long id) {
        return auditService.submitForReview(id);
    }

    @PostMapping("/{id}/return")
    public AuditSummaryResponse returnAudit(@PathVariable Long id, @Valid @RequestBody ReturnAuditRequest body) {
        return auditService.returnAudit(id, body);
    }

    @PostMapping("/{id}/close")
    public AuditSummaryResponse close(@PathVariable Long id) {
        return auditService.closeAudit(id);
    }
}
