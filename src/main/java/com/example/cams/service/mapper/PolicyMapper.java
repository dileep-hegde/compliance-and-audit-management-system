package com.example.cams.service.mapper;

import com.example.cams.domain.entity.PolicyControl;
import com.example.cams.domain.entity.PolicyFramework;
import com.example.cams.dto.policy.PolicyControlDto;
import com.example.cams.dto.policy.PolicyResponse;

import java.util.List;

public final class PolicyMapper {

    private PolicyMapper() {
    }

    public static PolicyResponse toResponse(PolicyFramework p) {
        List<PolicyControlDto> controls = p.getControls().stream()
                .map(PolicyMapper::toDto)
                .toList();
        return new PolicyResponse(
                p.getId(),
                p.getCode(),
                p.getName(),
                p.getDescription(),
                p.getFrameworkCategory(),
                p.getOrganization().getId(),
                controls
        );
    }

    public static PolicyControlDto toDto(PolicyControl c) {
        return new PolicyControlDto(c.getId(), c.getControlCode(), c.getAssessmentQuestion());
    }
}
