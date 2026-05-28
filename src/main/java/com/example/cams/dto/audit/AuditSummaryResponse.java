package com.example.cams.dto.audit;

import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.AuditType;

import java.time.LocalDate;

public record AuditSummaryResponse(
        Long id,
        String name,
        AuditType type,
        AuditStatus status,
        LocalDate scheduledStartDate,
        LocalDate scheduledEndDate,
        String auditorName,
        String reviewerName
) {
}
