package com.example.cams.dto.audit;

import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.AuditType;
import com.example.cams.dto.policy.PolicyResponse;

import java.time.LocalDate;
import java.util.List;

public record AuditDetailsResponse(
        Long id,
        String name,
        AuditType type,
        AuditStatus status,
        LocalDate scheduledStartDate,
        LocalDate scheduledEndDate,
        String auditorName,
        String reviewerName,
        List<PolicyResponse> policies,
        Completion auditCompletion,
        Completion reviewCompletion
) {
    public record Completion(long audited, long total) {
    }
}
