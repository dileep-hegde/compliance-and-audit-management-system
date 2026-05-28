package com.example.cams.dto.assessment;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record BulkReviewRequest(
        @NotEmpty
        List<Long> assessmentIds
) {
}
