package com.example.cams.dto.policy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PolicyRequest(
        @NotNull
        Long organizationId,

        @NotBlank
        @Size(max = 64)
        String code,

        @NotBlank
        @Size(max = 200)
        String name,

        String description,

        @Size(max = 120)
        String frameworkCategory,

        @Valid
        List<PolicyControlDto> controls
) {
}
