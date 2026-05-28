package com.example.cams.dto.assessment;

public record AssessmentReviewRequest(
        boolean returnAuditFlag,
        String returnReason
) {
}
