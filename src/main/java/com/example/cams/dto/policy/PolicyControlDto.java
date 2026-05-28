package com.example.cams.dto.policy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PolicyControlDto(
        Long id,

        @NotBlank
        @Size(max = 32)
        String controlCode,

        @NotBlank
        String assessmentQuestion
) {
}
