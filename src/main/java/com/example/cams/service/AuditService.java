package com.example.cams.service;

import com.example.cams.domain.entity.Audit;
import com.example.cams.domain.entity.ControlAssessment;
import com.example.cams.domain.entity.Organization;
import com.example.cams.domain.entity.PolicyControl;
import com.example.cams.domain.entity.PolicyFramework;
import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.AuditType;
import com.example.cams.domain.enums.ReviewStatus;
import com.example.cams.dto.audit.AuditDetailsResponse;
import com.example.cams.dto.audit.AuditSummaryResponse;
import com.example.cams.dto.audit.CreateExternalAuditRequest;
import com.example.cams.dto.audit.CreateUserGeneratedAuditRequest;
import com.example.cams.dto.audit.ReturnAuditRequest;
import com.example.cams.dto.policy.PolicyResponse;
import com.example.cams.exception.BusinessRuleException;
import com.example.cams.exception.NotFoundException;
import com.example.cams.exception.SubmissionGateException;
import com.example.cams.repository.AuditRepository;
import com.example.cams.repository.ControlAssessmentRepository;
import com.example.cams.repository.OrganizationRepository;
import com.example.cams.repository.PolicyFrameworkRepository;
import com.example.cams.security.Roles;
import com.example.cams.security.SecurityContextHolder;
import com.example.cams.service.mapper.AuditMapper;
import com.example.cams.service.mapper.PolicyMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Set;

@Service
public class AuditService {

    private final AuditRepository auditRepo;
    private final ControlAssessmentRepository assessmentRepo;
    private final PolicyFrameworkRepository policyRepo;
    private final OrganizationRepository orgRepo;

    public AuditService(AuditRepository auditRepo,
                        ControlAssessmentRepository assessmentRepo,
                        PolicyFrameworkRepository policyRepo,
                        OrganizationRepository orgRepo) {
        this.auditRepo = auditRepo;
        this.assessmentRepo = assessmentRepo;
        this.policyRepo = policyRepo;
        this.orgRepo = orgRepo;
    }

    @Transactional
    public AuditSummaryResponse createUserGenerated(CreateUserGeneratedAuditRequest req) {
        SecurityContextHolder.requireRole(Roles.ADMIN);
        Audit audit = buildAndPersist(
                req.organizationId(),
                req.name(),
                AuditType.USER_GENERATED,
                AuditStatus.IN_PROGRESS,
                req.scheduledStartDate(),
                req.scheduledEndDate(),
                req.auditorName(),
                req.reviewerName(),
                req.policyIds()
        );
        return AuditMapper.toSummary(audit);
    }

    @Transactional
    public AuditSummaryResponse createExternal(CreateExternalAuditRequest req) {
        SecurityContextHolder.requireRole(Roles.ADMIN);
        Audit audit = buildAndPersist(
                req.organizationId(),
                req.name(),
                AuditType.EXTERNAL,
                AuditStatus.IN_PROGRESS,
                req.scheduledStartDate(),
                req.scheduledEndDate(),
                req.auditorName(),
                req.reviewerName(),
                req.policyIds()
        );
        return AuditMapper.toSummary(audit);
    }

    @Transactional(readOnly = true)
    public Page<AuditSummaryResponse> search(AuditStatus status, AuditType type, String search, Pageable pageable) {
        Long orgId = currentOrgId();
        String normalized = StringUtils.hasText(search) ? search.trim() : null;
        return auditRepo.search(orgId, status, type, normalized, pageable).map(AuditMapper::toSummary);
    }

    @Transactional(readOnly = true)
    public AuditDetailsResponse get(Long id) {
        Audit audit = requireAudit(id);
        long total = assessmentRepo.countByAudit_Id(id);
        long audited = assessmentRepo.countByAudit_IdAndComplianceStatusIsNotNull(id);
        long reviewed = assessmentRepo.countByAudit_IdAndReviewStatus(id, ReviewStatus.REVIEWED);
        return AuditMapper.toDetails(audit, audited, reviewed, total);
    }

    @Transactional(readOnly = true)
    public PolicyResponse getPolicyForAudit(Long auditId, Long policyId) {
        Audit audit = requireAudit(auditId);
        PolicyFramework policy = audit.getPolicies().stream()
                .filter(p -> p.getId().equals(policyId))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleException(
                        "Policy " + policyId + " is not bound to audit " + auditId));
        return PolicyMapper.toResponse(policy);
    }

    @Transactional
    public AuditSummaryResponse submitForReview(Long auditId) {
        SecurityContextHolder.requireRole(Roles.AUDITOR);
        Audit audit = requireAudit(auditId);
        ensureMutable(audit);
        if (audit.getStatus() != AuditStatus.IN_PROGRESS) {
            throw new BusinessRuleException(
                    "Audit must be IN_PROGRESS to submit for review; current status: " + audit.getStatus());
        }
        long total = assessmentRepo.countByAudit_Id(auditId);
        long audited = assessmentRepo.countByAudit_IdAndComplianceStatusIsNotNull(auditId);
        if (audited < total) {
            throw new SubmissionGateException(total, audited);
        }
        audit.setStatus(AuditStatus.IN_REVIEW);
        return AuditMapper.toSummary(audit);
    }

    @Transactional
    public AuditSummaryResponse returnAudit(Long auditId, ReturnAuditRequest req) {
        SecurityContextHolder.requireRole(Roles.REVIEWER);
        if (!StringUtils.hasText(req.reason())) {
            throw new BusinessRuleException("Reason for return is required");
        }
        Audit audit = requireAudit(auditId);
        ensureMutable(audit);
        if (audit.getStatus() != AuditStatus.IN_REVIEW) {
            throw new BusinessRuleException(
                    "Audit must be IN_REVIEW to be returned; current status: " + audit.getStatus());
        }
        audit.setStatus(AuditStatus.RETURN);
        return AuditMapper.toSummary(audit);
    }

    @Transactional
    public AuditSummaryResponse closeAudit(Long auditId) {
        SecurityContextHolder.requireRole(Roles.REVIEWER);
        Audit audit = requireAudit(auditId);
        if (audit.getStatus() == AuditStatus.CLOSED) {
            throw new BusinessRuleException("Audit is already CLOSED and is immutable");
        }
        if (audit.getStatus() != AuditStatus.IN_REVIEW) {
            throw new BusinessRuleException(
                    "Audit must be IN_REVIEW to be closed; current status: " + audit.getStatus());
        }
        long total = assessmentRepo.countByAudit_Id(auditId);
        long reviewed = assessmentRepo.countByAudit_IdAndReviewStatus(auditId, ReviewStatus.REVIEWED);
        if (reviewed < total) {
            throw new BusinessRuleException(
                    "Audit cannot be closed: " + reviewed + " of " + total + " controls reviewed");
        }
        audit.setStatus(AuditStatus.CLOSED);
        return AuditMapper.toSummary(audit);
    }

    public Audit requireAudit(Long auditId) {
        return auditRepo.findById(auditId)
                .orElseThrow(() -> NotFoundException.of("Audit", auditId));
    }

    private void ensureMutable(Audit audit) {
        if (audit.getStatus() == AuditStatus.CLOSED) {
            throw new BusinessRuleException("Audit is CLOSED and immutable");
        }
    }

    private Long currentOrgId() {
        Long org = SecurityContextHolder.get().organizationId();
        return org != null ? org : 0L;
    }

    private Audit buildAndPersist(Long orgId, String name, AuditType type, AuditStatus initialStatus,
                                  java.time.LocalDate start, java.time.LocalDate end,
                                  String auditor, String reviewer, Set<Long> policyIds) {
        if (end != null && start != null && end.isBefore(start)) {
            throw new BusinessRuleException("Scheduled end date must not precede start date");
        }
        Organization org = orgRepo.findById(orgId)
                .orElseThrow(() -> NotFoundException.of("Organization", orgId));

        List<PolicyFramework> policies = policyRepo.findAllById(policyIds);
        if (policies.size() != policyIds.size()) {
            throw new NotFoundException("One or more policies could not be resolved: requested=" + policyIds);
        }

        Audit audit = Audit.builder()
                .name(name)
                .type(type)
                .status(initialStatus)
                .scheduledStartDate(start)
                .scheduledEndDate(end)
                .auditorName(auditor)
                .reviewerName(reviewer)
                .organization(org)
                .build();
        audit.getPolicies().addAll(policies);

        for (PolicyFramework p : policies) {
            for (PolicyControl c : p.getControls()) {
                audit.addAssessment(ControlAssessment.builder()
                        .audit(audit)
                        .policy(p)
                        .controlCode(c.getControlCode())
                        .assessmentQuestion(c.getAssessmentQuestion())
                        .reviewStatus(ReviewStatus.PENDING)
                        .returnAuditFlag(false)
                        .build());
            }
        }

        return auditRepo.save(audit);
    }
}
