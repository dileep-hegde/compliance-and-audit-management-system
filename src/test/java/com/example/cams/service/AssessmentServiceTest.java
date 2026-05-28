package com.example.cams.service;

import com.example.cams.domain.entity.Audit;
import com.example.cams.domain.entity.ControlAssessment;
import com.example.cams.domain.entity.PolicyFramework;
import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.ComplianceStatus;
import com.example.cams.domain.enums.ReviewStatus;
import com.example.cams.domain.enums.RiskRating;
import com.example.cams.dto.assessment.AssessmentResponse;
import com.example.cams.dto.assessment.AssessmentReviewRequest;
import com.example.cams.dto.assessment.AssessmentUpdateRequest;
import com.example.cams.dto.assessment.BulkReviewRequest;
import com.example.cams.dto.assessment.BulkReviewResponse;
import com.example.cams.exception.BusinessRuleException;
import com.example.cams.exception.ForbiddenException;
import com.example.cams.repository.AuditRepository;
import com.example.cams.repository.ControlAssessmentRepository;
import com.example.cams.security.Roles;
import com.example.cams.security.SecurityContextHolder;
import com.example.cams.security.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssessmentServiceTest {

    @Mock
    ControlAssessmentRepository assessmentRepo;

    @Mock
    AuditRepository auditRepo;

    @InjectMocks
    AssessmentService service;

    private Audit audit;
    private ControlAssessment assessment;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.AUDITOR, 100L));

        audit = new Audit();
        audit.setId(10L);
        audit.setStatus(AuditStatus.IN_PROGRESS);

        PolicyFramework policy = new PolicyFramework();
        policy.setId(20L);

        assessment = new ControlAssessment();
        assessment.setId(50L);
        assessment.setAudit(audit);
        assessment.setPolicy(policy);
        assessment.setControlCode("PM.1.1");
        assessment.setAssessmentQuestion("Are patches applied within SLA?");
        assessment.setReviewStatus(ReviewStatus.PENDING);

        lenient().when(assessmentRepo.findById(50L)).thenReturn(Optional.of(assessment));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clear();
    }

    @Test
    void update_nonCompliant_requiresFindingsCategoryAndRisk() {
        AssessmentUpdateRequest req = new AssessmentUpdateRequest(
                "obs", ComplianceStatus.NON_COMPLIANT, null, null, null);

        assertThatThrownBy(() -> service.updateAssessment(10L, 50L, req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Non-compliant");
    }

    @Test
    void update_nonCompliant_persistsFindingsWhenComplete() {
        AssessmentUpdateRequest req = new AssessmentUpdateRequest(
                "obs", ComplianceStatus.NON_COMPLIANT,
                "Patches missing on 12 hosts", "Operational", RiskRating.HIGH);

        AssessmentResponse out = service.updateAssessment(10L, 50L, req);

        assertThat(out.complianceStatus()).isEqualTo(ComplianceStatus.NON_COMPLIANT);
        assertThat(out.auditFindings()).isEqualTo("Patches missing on 12 hosts");
        assertThat(out.findingsCategory()).isEqualTo("Operational");
        assertThat(out.riskRating()).isEqualTo(RiskRating.HIGH);
    }

    @Test
    void update_compliant_wipesStaleFindings() {
        assessment.setAuditFindings("stale");
        assessment.setFindingsCategory("stale-category");
        assessment.setRiskRating(RiskRating.HIGH);

        AssessmentUpdateRequest req = new AssessmentUpdateRequest(
                "looks good", ComplianceStatus.COMPLIANT,
                "leftover client payload",
                "leftover category",
                RiskRating.LOW);

        AssessmentResponse out = service.updateAssessment(10L, 50L, req);

        assertThat(out.complianceStatus()).isEqualTo(ComplianceStatus.COMPLIANT);
        assertThat(out.auditFindings()).isNull();
        assertThat(out.findingsCategory()).isNull();
        assertThat(out.riskRating()).isNull();
    }

    @Test
    void update_assessmentBelongingToDifferentAudit_isRejected() {
        AssessmentUpdateRequest req = new AssessmentUpdateRequest(
                "obs", ComplianceStatus.COMPLIANT, null, null, null);

        assertThatThrownBy(() -> service.updateAssessment(999L, 50L, req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void update_requiresAuditorRole() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.REVIEWER, 100L));

        AssessmentUpdateRequest req = new AssessmentUpdateRequest(
                "obs", ComplianceStatus.COMPLIANT, null, null, null);

        assertThatThrownBy(() -> service.updateAssessment(10L, 50L, req))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void update_rejectsWhenAuditClosed() {
        audit.setStatus(AuditStatus.CLOSED);

        AssessmentUpdateRequest req = new AssessmentUpdateRequest(
                "obs", ComplianceStatus.COMPLIANT, null, null, null);

        assertThatThrownBy(() -> service.updateAssessment(10L, 50L, req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("IN_PROGRESS or RETURN");
    }

    @Test
    void review_returnFlagTrue_requiresReason() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_REVIEW);

        AssessmentReviewRequest req = new AssessmentReviewRequest(true, "  ");

        assertThatThrownBy(() -> service.reviewAssessment(10L, 50L, req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Return reason");
    }

    @Test
    void review_returnFlagTrue_flipsAuditToReturn() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_REVIEW);

        AssessmentReviewRequest req = new AssessmentReviewRequest(true, "Findings need clarification");

        AssessmentResponse out = service.reviewAssessment(10L, 50L, req);

        assertThat(out.returnAuditFlag()).isTrue();
        assertThat(out.returnReason()).isEqualTo("Findings need clarification");
        assertThat(out.reviewStatus()).isEqualTo(ReviewStatus.PENDING);
        assertThat(audit.getStatus()).isEqualTo(AuditStatus.RETURN);
    }

    @Test
    void review_returnFlagFalse_marksReviewed() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_REVIEW);

        AssessmentReviewRequest req = new AssessmentReviewRequest(false, null);

        AssessmentResponse out = service.reviewAssessment(10L, 50L, req);

        assertThat(out.returnAuditFlag()).isFalse();
        assertThat(out.reviewStatus()).isEqualTo(ReviewStatus.REVIEWED);
        assertThat(audit.getStatus()).isEqualTo(AuditStatus.IN_REVIEW);
    }

    @Test
    void bulkReview_updatesWhenAuditInReview() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_REVIEW);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));
        when(assessmentRepo.bulkMarkReviewed(any(), any())).thenReturn(3);

        BulkReviewResponse out = service.bulkReview(10L, new BulkReviewRequest(List.of(1L, 2L, 3L)));

        assertThat(out.updated()).isEqualTo(3);
    }

    @Test
    void bulkReview_rejectsWhenAuditNotInReview() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_PROGRESS);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));

        assertThatThrownBy(() -> service.bulkReview(10L, new BulkReviewRequest(List.of(1L))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("IN_REVIEW");
    }

    @Test
    void bulkReview_requiresReviewerRole() {
        SecurityContextHolder.set(new UserContext(1L, "Test", Roles.AUDITOR, 100L));

        assertThatThrownBy(() -> service.bulkReview(10L, new BulkReviewRequest(List.of(1L))))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void listForPolicy_returnsMappedResponses() {
        when(assessmentRepo.findAllByAudit_IdAndPolicy_IdOrderByControlCodeAsc(10L, 20L))
                .thenReturn(List.of(assessment));

        List<AssessmentResponse> out = service.listForPolicy(10L, 20L);

        assertThat(out).hasSize(1);
        assertThat(out.get(0).controlCode()).isEqualTo("PM.1.1");
    }
}
