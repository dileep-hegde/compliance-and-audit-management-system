package com.example.cams.controller;

import com.example.cams.dto.assessment.AssessmentResponse;
import com.example.cams.dto.assessment.AssessmentReviewRequest;
import com.example.cams.dto.assessment.AssessmentUpdateRequest;
import com.example.cams.dto.assessment.BulkReviewRequest;
import com.example.cams.dto.assessment.BulkReviewResponse;
import com.example.cams.service.AssessmentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/audits/{auditId}")
public class AssessmentController {

    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @GetMapping("/policies/{policyId}/assessments")
    public List<AssessmentResponse> listForPolicy(@PathVariable Long auditId, @PathVariable Long policyId) {
        return assessmentService.listForPolicy(auditId, policyId);
    }

    @PutMapping("/assessments/{assessmentId}")
    public AssessmentResponse update(
            @PathVariable Long auditId,
            @PathVariable Long assessmentId,
            @Valid @RequestBody AssessmentUpdateRequest body) {
        return assessmentService.updateAssessment(auditId, assessmentId, body);
    }

    @PutMapping("/assessments/{assessmentId}/review")
    public AssessmentResponse review(
            @PathVariable Long auditId,
            @PathVariable Long assessmentId,
            @Valid @RequestBody AssessmentReviewRequest body) {
        return assessmentService.reviewAssessment(auditId, assessmentId, body);
    }

    @PostMapping("/assessments/bulk-review")
    public BulkReviewResponse bulkReview(
            @PathVariable Long auditId,
            @Valid @RequestBody BulkReviewRequest body) {
        return assessmentService.bulkReview(auditId, body);
    }
}
