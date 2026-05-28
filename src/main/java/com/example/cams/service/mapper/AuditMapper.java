package com.example.cams.service.mapper;

import com.example.cams.domain.entity.Audit;
import com.example.cams.dto.audit.AuditDetailsResponse;
import com.example.cams.dto.audit.AuditSummaryResponse;
import com.example.cams.dto.policy.PolicyResponse;

import java.util.List;

public final class AuditMapper {

    private AuditMapper() {
    }

    public static AuditSummaryResponse toSummary(Audit a) {
        return new AuditSummaryResponse(
                a.getId(),
                a.getName(),
                a.getType(),
                a.getStatus(),
                a.getScheduledStartDate(),
                a.getScheduledEndDate(),
                a.getAuditorName(),
                a.getReviewerName()
        );
    }

    public static AuditDetailsResponse toDetails(Audit a,
                                                 long auditedCount,
                                                 long reviewedCount,
                                                 long totalCount) {
        List<PolicyResponse> policies = a.getPolicies().stream()
                .map(PolicyMapper::toResponse)
                .toList();
        return new AuditDetailsResponse(
                a.getId(),
                a.getName(),
                a.getType(),
                a.getStatus(),
                a.getScheduledStartDate(),
                a.getScheduledEndDate(),
                a.getAuditorName(),
                a.getReviewerName(),
                policies,
                new AuditDetailsResponse.Completion(auditedCount, totalCount),
                new AuditDetailsResponse.Completion(reviewedCount, totalCount)
        );
    }
}
