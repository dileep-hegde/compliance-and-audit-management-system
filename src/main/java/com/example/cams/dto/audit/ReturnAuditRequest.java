package com.example.cams.dto.audit;

import jakarta.validation.constraints.NotBlank;

public record ReturnAuditRequest(
        @NotBlank
        String reason
) {
}
