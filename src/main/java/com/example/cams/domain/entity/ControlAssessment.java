package com.example.cams.domain.entity;

import com.example.cams.domain.enums.ComplianceStatus;
import com.example.cams.domain.enums.ReviewStatus;
import com.example.cams.domain.enums.RiskRating;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "control_assessments",
        indexes = {
                @Index(name = "idx_assessment_audit", columnList = "audit_id"),
                @Index(name = "idx_assessment_audit_policy", columnList = "audit_id, policy_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ControlAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audit_id", nullable = false)
    private Audit audit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private PolicyFramework policy;

    @Column(name = "control_code", nullable = false, length = 32)
    private String controlCode;

    @Column(name = "assessment_question", nullable = false, columnDefinition = "TEXT")
    private String assessmentQuestion;

    @Column(name = "observation", columnDefinition = "TEXT")
    private String observation;

    @Enumerated(EnumType.STRING)
    @Column(name = "compliance_status", length = 32)
    private ComplianceStatus complianceStatus;

    @Column(name = "audit_findings", columnDefinition = "TEXT")
    private String auditFindings;

    @Column(name = "findings_category", length = 120)
    private String findingsCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_rating", length = 16)
    private RiskRating riskRating;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 16)
    @Builder.Default
    private ReviewStatus reviewStatus = ReviewStatus.PENDING;

    @Column(name = "return_audit_flag", nullable = false)
    @Builder.Default
    private boolean returnAuditFlag = false;

    @Column(name = "return_reason", columnDefinition = "TEXT")
    private String returnReason;

    @Version
    private Long version;

    public boolean isAudited() {
        return complianceStatus != null;
    }
}
