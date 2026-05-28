package com.example.cams.service.mapper;

import com.example.cams.domain.entity.ControlAssessment;
import com.example.cams.dto.assessment.AssessmentResponse;

public final class AssessmentMapper {

    private AssessmentMapper() {
    }

    public static AssessmentResponse toResponse(ControlAssessment a) {
        return new AssessmentResponse(
                a.getId(),
                a.getAudit().getId(),
                a.getPolicy().getId(),
                a.getControlCode(),
                a.getAssessmentQuestion(),
                a.getObservation(),
                a.getComplianceStatus(),
                a.getAuditFindings(),
                a.getFindingsCategory(),
                a.getRiskRating(),
                a.getReviewStatus(),
                a.isReturnAuditFlag(),
                a.getReturnReason()
        );
    }
}
