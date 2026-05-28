package com.example.cams.repository;

import com.example.cams.domain.entity.PolicyFramework;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyFrameworkRepository extends JpaRepository<PolicyFramework, Long> {

    Page<PolicyFramework> findAllByOrganization_Id(Long organizationId, Pageable pageable);

    Page<PolicyFramework> findAllByOrganization_IdAndFrameworkCategoryIgnoreCase(
            Long organizationId, String frameworkCategory, Pageable pageable);
}
