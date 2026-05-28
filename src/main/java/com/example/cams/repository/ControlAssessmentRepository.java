package com.example.cams.repository;

import com.example.cams.domain.entity.ControlAssessment;
import com.example.cams.domain.enums.ReviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ControlAssessmentRepository extends JpaRepository<ControlAssessment, Long> {

    List<ControlAssessment> findAllByAudit_IdOrderByPolicy_IdAscControlCodeAsc(Long auditId);

    List<ControlAssessment> findAllByAudit_IdAndPolicy_IdOrderByControlCodeAsc(Long auditId, Long policyId);

    long countByAudit_Id(Long auditId);

    long countByAudit_IdAndComplianceStatusIsNotNull(Long auditId);

    long countByAudit_IdAndReviewStatus(Long auditId, ReviewStatus reviewStatus);

    @Modifying
    @Query("""
            UPDATE ControlAssessment c
               SET c.reviewStatus = com.example.cams.domain.enums.ReviewStatus.REVIEWED
             WHERE c.audit.id = :auditId
               AND c.id IN :ids
            """)
    int bulkMarkReviewed(@Param("auditId") Long auditId, @Param("ids") List<Long> ids);
}
