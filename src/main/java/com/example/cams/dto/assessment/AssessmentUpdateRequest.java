package com.example.cams.dto.assessment;

import com.example.cams.domain.enums.ComplianceStatus;
import com.example.cams.domain.enums.RiskRating;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssessmentUpdateRequest(
        String observation,

        @NotNull
        ComplianceStatus complianceStatus,

        String auditFindings,

        @Size(max = 120)
        String findingsCategory,

        RiskRating riskRating
) {
}
