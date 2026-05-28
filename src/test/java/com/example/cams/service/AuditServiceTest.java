package com.example.cams.service;

import com.example.cams.domain.entity.Audit;
import com.example.cams.domain.entity.Organization;
import com.example.cams.domain.entity.PolicyControl;
import com.example.cams.domain.entity.PolicyFramework;
import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.AuditType;
import com.example.cams.domain.enums.ReviewStatus;
import com.example.cams.dto.audit.AuditDetailsResponse;
import com.example.cams.dto.audit.AuditSummaryResponse;
import com.example.cams.dto.audit.CreateUserGeneratedAuditRequest;
import com.example.cams.dto.audit.ReturnAuditRequest;
import com.example.cams.exception.BusinessRuleException;
import com.example.cams.exception.NotFoundException;
import com.example.cams.exception.SubmissionGateException;
import com.example.cams.repository.AuditRepository;
import com.example.cams.repository.ControlAssessmentRepository;
import com.example.cams.repository.OrganizationRepository;
import com.example.cams.repository.PolicyFrameworkRepository;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock AuditRepository auditRepo;
    @Mock ControlAssessmentRepository assessmentRepo;
    @Mock PolicyFrameworkRepository policyRepo;
    @Mock OrganizationRepository orgRepo;

    @InjectMocks AuditService service;

    private Audit audit;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.set(new UserContext(1L, "Auditor", Roles.AUDITOR, 100L));
        audit = new Audit();
        audit.setId(10L);
        audit.setName("Q2 Audit");
        audit.setType(AuditType.USER_GENERATED);
        audit.setStatus(AuditStatus.IN_PROGRESS);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clear();
    }

    @Test
    void submitForReview_gatesOnIncompleteAssessments() {
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));
        when(assessmentRepo.countByAudit_Id(10L)).thenReturn(24L);
        when(assessmentRepo.countByAudit_IdAndComplianceStatusIsNotNull(10L)).thenReturn(18L);

        assertThatThrownBy(() -> service.submitForReview(10L))
                .isInstanceOfSatisfying(SubmissionGateException.class, ex -> {
                    assertThat(ex.getTotal()).isEqualTo(24);
                    assertThat(ex.getAudited()).isEqualTo(18);
                    assertThat(ex.getPending()).isEqualTo(6);
                });
        assertThat(audit.getStatus()).isEqualTo(AuditStatus.IN_PROGRESS);
    }

    @Test
    void submitForReview_succeedsWhenAllAudited() {
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));
        when(assessmentRepo.countByAudit_Id(10L)).thenReturn(24L);
        when(assessmentRepo.countByAudit_IdAndComplianceStatusIsNotNull(10L)).thenReturn(24L);

        AuditSummaryResponse out = service.submitForReview(10L);

        assertThat(out.status()).isEqualTo(AuditStatus.IN_REVIEW);
        assertThat(audit.getStatus()).isEqualTo(AuditStatus.IN_REVIEW);
    }

    @Test
    void submitForReview_rejectsWhenNotInProgress() {
        audit.setStatus(AuditStatus.NEW);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));

        assertThatThrownBy(() -> service.submitForReview(10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("IN_PROGRESS");
    }

    @Test
    void submitForReview_rejectsWhenAuditClosed() {
        audit.setStatus(AuditStatus.CLOSED);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));

        assertThatThrownBy(() -> service.submitForReview(10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("CLOSED");
    }

    @Test
    void get_includesCompletionCounts() {
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));
        when(assessmentRepo.countByAudit_Id(10L)).thenReturn(24L);
        when(assessmentRepo.countByAudit_IdAndComplianceStatusIsNotNull(10L)).thenReturn(18L);
        when(assessmentRepo.countByAudit_IdAndReviewStatus(10L, ReviewStatus.REVIEWED)).thenReturn(5L);

        AuditDetailsResponse out = service.get(10L);

        assertThat(out.auditCompletion().audited()).isEqualTo(18);
        assertThat(out.auditCompletion().total()).isEqualTo(24);
        assertThat(out.reviewCompletion().audited()).isEqualTo(5);
        assertThat(out.reviewCompletion().total()).isEqualTo(24);
    }

    @Test
    void returnAudit_requiresReviewerRole() {
        // @BeforeEach context is AUDITOR; service must reject before touching repos
        assertThatThrownBy(() -> service.returnAudit(10L, new ReturnAuditRequest("missing context")))
                .isInstanceOf(com.example.cams.exception.ForbiddenException.class);
    }

    @Test
    void returnAudit_requiresInReviewStatus() {
        SecurityContextHolder.set(new UserContext(1L, "R", Roles.REVIEWER, 100L));
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));

        assertThatThrownBy(() -> service.returnAudit(10L, new ReturnAuditRequest("missing context")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("IN_REVIEW");
    }

    @Test
    void returnAudit_flipsToReturn() {
        SecurityContextHolder.set(new UserContext(1L, "R", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_REVIEW);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));

        AuditSummaryResponse out = service.returnAudit(10L, new ReturnAuditRequest("missing context"));

        assertThat(out.status()).isEqualTo(AuditStatus.RETURN);
    }

    @Test
    void close_rejectsWhenNotAllReviewed() {
        SecurityContextHolder.set(new UserContext(1L, "R", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_REVIEW);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));
        when(assessmentRepo.countByAudit_Id(10L)).thenReturn(10L);
        when(assessmentRepo.countByAudit_IdAndReviewStatus(10L, ReviewStatus.REVIEWED)).thenReturn(8L);

        assertThatThrownBy(() -> service.closeAudit(10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("8 of 10");
    }

    @Test
    void close_succeedsWhenAllReviewed() {
        SecurityContextHolder.set(new UserContext(1L, "R", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.IN_REVIEW);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));
        when(assessmentRepo.countByAudit_Id(10L)).thenReturn(10L);
        when(assessmentRepo.countByAudit_IdAndReviewStatus(10L, ReviewStatus.REVIEWED)).thenReturn(10L);

        AuditSummaryResponse out = service.closeAudit(10L);

        assertThat(out.status()).isEqualTo(AuditStatus.CLOSED);
    }

    @Test
    void close_rejectsWhenAlreadyClosed() {
        SecurityContextHolder.set(new UserContext(1L, "R", Roles.REVIEWER, 100L));
        audit.setStatus(AuditStatus.CLOSED);
        when(auditRepo.findById(10L)).thenReturn(Optional.of(audit));

        assertThatThrownBy(() -> service.closeAudit(10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already CLOSED");
    }

    @Test
    void createUserGenerated_rejectsEndBeforeStart() {
        SecurityContextHolder.set(new UserContext(1L, "A", Roles.ADMIN, 100L));

        CreateUserGeneratedAuditRequest req = new CreateUserGeneratedAuditRequest(
                100L, "Q2 Audit",
                LocalDate.of(2026, 6, 30),
                LocalDate.of(2026, 6, 1),
                "auditor", "reviewer", Set.of(7L));

        assertThatThrownBy(() -> service.createUserGenerated(req))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("end date");
    }

    @Test
    void createUserGenerated_failsWhenPolicyMissing() {
        SecurityContextHolder.set(new UserContext(1L, "A", Roles.ADMIN, 100L));
        Organization org = new Organization();
        org.setId(100L);
        when(orgRepo.findById(100L)).thenReturn(Optional.of(org));
        when(policyRepo.findAllById(any())).thenReturn(List.of());

        CreateUserGeneratedAuditRequest req = new CreateUserGeneratedAuditRequest(
                100L, "Q2 Audit",
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 30),
                "auditor", "reviewer", Set.of(7L));

        assertThatThrownBy(() -> service.createUserGenerated(req))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("policies");
    }

    @Test
    void createUserGenerated_seedsAssessmentsFromPolicyControls() {
        SecurityContextHolder.set(new UserContext(1L, "A", Roles.ADMIN, 100L));

        Organization org = new Organization();
        org.setId(100L);
        when(orgRepo.findById(100L)).thenReturn(Optional.of(org));

        PolicyFramework p = new PolicyFramework();
        p.setId(7L);
        p.setCode("PM");
        p.setName("Patch Management");
        p.setOrganization(org);
        p.addControl(PolicyControl.builder().controlCode("PM.1.1").assessmentQuestion("Q1").build());
        p.addControl(PolicyControl.builder().controlCode("PM.1.2").assessmentQuestion("Q2").build());
        when(policyRepo.findAllById(any())).thenReturn(List.of(p));
        when(auditRepo.save(any(Audit.class))).thenAnswer(inv -> {
            Audit a = inv.getArgument(0);
            a.setId(11L);
            return a;
        });

        CreateUserGeneratedAuditRequest req = new CreateUserGeneratedAuditRequest(
                100L, "Q2 Audit",
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 30),
                "auditor", "reviewer", Set.of(7L));

        AuditSummaryResponse out = service.createUserGenerated(req);

        assertThat(out.id()).isEqualTo(11L);
        assertThat(out.type()).isEqualTo(AuditType.USER_GENERATED);
        assertThat(out.status()).isEqualTo(AuditStatus.IN_PROGRESS);
    }
}
