package com.example.cams.repository;

import com.example.cams.domain.entity.Audit;
import com.example.cams.domain.enums.AuditStatus;
import com.example.cams.domain.enums.AuditType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditRepository extends JpaRepository<Audit, Long> {

    @Query("""
            SELECT a FROM Audit a
            WHERE a.organization.id = :orgId
              AND (:status   IS NULL OR a.status = :status)
              AND (:type     IS NULL OR a.type   = :type)
              AND (:search   IS NULL OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Audit> search(
            @Param("orgId")  Long orgId,
            @Param("status") AuditStatus status,
            @Param("type")   AuditType type,
            @Param("search") String search,
            Pageable pageable
    );
}
