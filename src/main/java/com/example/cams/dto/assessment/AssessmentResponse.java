package com.example.cams.dto.assessment;

import com.example.cams.domain.enums.ComplianceStatus;
import com.example.cams.domain.enums.ReviewStatus;
import com.example.cams.domain.enums.RiskRating;

public record AssessmentResponse(
        Long id,
        Long auditId,
        Long policyId,
        String controlCode,
        String assessmentQuestion,
        String observation,
        ComplianceStatus complianceStatus,
        String auditFindings,
        String findingsCategory,
        RiskRating riskRating,
        ReviewStatus reviewStatus,
        boolean returnAuditFlag,
        String returnReason
) {
}
