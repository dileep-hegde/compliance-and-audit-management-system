package com.example.cams.repository;

import com.example.cams.domain.entity.PolicyControl;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PolicyControlRepository extends JpaRepository<PolicyControl, Long> {

    List<PolicyControl> findAllByPolicy_IdOrderByControlCodeAsc(Long policyId);
}
