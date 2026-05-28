package com.example.cams.service;

import com.example.cams.domain.entity.Audit;
import com.example.cams.domain.entity.ControlAssessment;
import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.ComplianceStatus;
import com.example.cams.domain.enums.ReviewStatus;
import com.example.cams.dto.assessment.AssessmentResponse;
import com.example.cams.dto.assessment.AssessmentReviewRequest;
import com.example.cams.dto.assessment.AssessmentUpdateRequest;
import com.example.cams.dto.assessment.BulkReviewRequest;
import com.example.cams.dto.assessment.BulkReviewResponse;
import com.example.cams.exception.BusinessRuleException;
import com.example.cams.exception.NotFoundException;
import com.example.cams.repository.AuditRepository;
import com.example.cams.repository.ControlAssessmentRepository;
import com.example.cams.security.Roles;
import com.example.cams.security.SecurityContextHolder;
import com.example.cams.service.mapper.AssessmentMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class AssessmentService {

    private final ControlAssessmentRepository assessmentRepo;
    private final AuditRepository auditRepo;

    public AssessmentService(ControlAssessmentRepository assessmentRepo, AuditRepository auditRepo) {
        this.assessmentRepo = assessmentRepo;
        this.auditRepo = auditRepo;
    }

    @Transactional(readOnly = true)
    public List<AssessmentResponse> listForPolicy(Long auditId, Long policyId) {
        return assessmentRepo.findAllByAudit_IdAndPolicy_IdOrderByControlCodeAsc(auditId, policyId)
                .stream()
                .map(AssessmentMapper::toResponse)
                .toList();
    }

    @Transactional
    public AssessmentResponse updateAssessment(Long auditId, Long assessmentId, AssessmentUpdateRequest req) {
        SecurityContextHolder.requireRole(Roles.AUDITOR);
        ControlAssessment a = requireAssessmentOnAudit(auditId, assessmentId);
        ensureAuditExecutable(a.getAudit());

        a.setObservation(req.observation());
        a.setComplianceStatus(req.complianceStatus());

        if (req.complianceStatus() == ComplianceStatus.NON_COMPLIANT) {
            if (!StringUtils.hasText(req.auditFindings())
                    || !StringUtils.hasText(req.findingsCategory())
                    || req.riskRating() == null) {
                throw new BusinessRuleException(
                        "Non-compliant assessments require auditFindings, findingsCategory and riskRating");
            }
            a.setAuditFindings(req.auditFindings());
            a.setFindingsCategory(req.findingsCategory());
            a.setRiskRating(req.riskRating());
        } else {
            // COMPLIANT or NOT_APPLICABLE: wipe stale tracking fields.
            a.setAuditFindings(null);
            a.setFindingsCategory(null);
            a.setRiskRating(null);
        }

        return AssessmentMapper.toResponse(a);
    }

    @Transactional
    public AssessmentResponse reviewAssessment(Long auditId, Long assessmentId, AssessmentReviewRequest req) {
        SecurityContextHolder.requireRole(Roles.REVIEWER);
        ControlAssessment a = requireAssessmentOnAudit(auditId, assessmentId);
        Audit audit = a.getAudit();
        if (audit.getStatus() != AuditStatus.IN_REVIEW) {
            throw new BusinessRuleException(
                    "Audit must be IN_REVIEW to review assessments; current status: " + audit.getStatus());
        }

        a.setReturnAuditFlag(req.returnAuditFlag());
        if (req.returnAuditFlag()) {
            if (!StringUtils.hasText(req.returnReason())) {
                throw new BusinessRuleException("Return reason is required when returnAuditFlag is true");
            }
            a.setReturnReason(req.returnReason());
            a.setReviewStatus(ReviewStatus.PENDING);
            audit.setStatus(AuditStatus.RETURN);
        } else {
            a.setReturnReason(null);
            a.setReviewStatus(ReviewStatus.REVIEWED);
        }
        return AssessmentMapper.toResponse(a);
    }

    @Transactional
    public BulkReviewResponse bulkReview(Long auditId, BulkReviewRequest req) {
        SecurityContextHolder.requireRole(Roles.REVIEWER);
        Audit audit = auditRepo.findById(auditId)
                .orElseThrow(() -> NotFoundException.of("Audit", auditId));
        if (audit.getStatus() != AuditStatus.IN_REVIEW) {
            throw new BusinessRuleException(
                    "Audit must be IN_REVIEW for bulk review; current status: " + audit.getStatus());
        }
        int updated = assessmentRepo.bulkMarkReviewed(auditId, req.assessmentIds());
        return new BulkReviewResponse(updated);
    }

    private ControlAssessment requireAssessmentOnAudit(Long auditId, Long assessmentId) {
        ControlAssessment a = assessmentRepo.findById(assessmentId)
                .orElseThrow(() -> NotFoundException.of("ControlAssessment", assessmentId));
        if (!a.getAudit().getId().equals(auditId)) {
            throw new BusinessRuleException(
                    "Assessment " + assessmentId + " does not belong to audit " + auditId);
        }
        return a;
    }

    private void ensureAuditExecutable(Audit audit) {
        if (audit.getStatus() != AuditStatus.IN_PROGRESS && audit.getStatus() != AuditStatus.RETURN) {
            throw new BusinessRuleException(
                    "Audit must be IN_PROGRESS or RETURN to edit assessments; current status: " + audit.getStatus());
        }
    }
}
