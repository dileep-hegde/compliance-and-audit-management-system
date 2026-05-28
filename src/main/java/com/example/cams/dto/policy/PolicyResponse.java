package com.example.cams.dto.policy;

import java.util.List;

public record PolicyResponse(
        Long id,
        String code,
        String name,
        String description,
        String frameworkCategory,
        Long organizationId,
        List<PolicyControlDto> controls
) {
}
