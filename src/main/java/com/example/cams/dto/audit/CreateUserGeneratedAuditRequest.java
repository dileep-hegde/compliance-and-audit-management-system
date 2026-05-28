package com.example.cams.dto.audit;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.Set;

public record CreateUserGeneratedAuditRequest(
        @NotNull
        Long organizationId,

        @NotBlank
        @Size(max = 200)
        String name,

        @NotNull
        LocalDate scheduledStartDate,

        @NotNull
        LocalDate scheduledEndDate,

        @Size(max = 200)
        String auditorName,

        @Size(max = 200)
        String reviewerName,

        @NotEmpty
        Set<Long> policyIds
) {
}
