package com.example.cams.service;

import com.example.cams.domain.entity.Organization;
import com.example.cams.domain.entity.PolicyControl;
import com.example.cams.domain.entity.PolicyFramework;
import com.example.cams.dto.policy.PolicyControlDto;
import com.example.cams.dto.policy.PolicyRequest;
import com.example.cams.dto.policy.PolicyResponse;
import com.example.cams.exception.NotFoundException;
import com.example.cams.repository.OrganizationRepository;
import com.example.cams.repository.PolicyFrameworkRepository;
import com.example.cams.security.Roles;
import com.example.cams.security.SecurityContextHolder;
import com.example.cams.service.mapper.PolicyMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class PolicyService {

    private final PolicyFrameworkRepository policyRepo;
    private final OrganizationRepository orgRepo;

    public PolicyService(PolicyFrameworkRepository policyRepo, OrganizationRepository orgRepo) {
        this.policyRepo = policyRepo;
        this.orgRepo = orgRepo;
    }

    @Transactional
    @CacheEvict(cacheNames = {"policies", "policyById", "policyControls"}, allEntries = true)
    public PolicyResponse create(PolicyRequest req) {
        SecurityContextHolder.requireRole(Roles.ADMIN);

        Organization org = orgRepo.findById(req.organizationId())
                .orElseThrow(() -> NotFoundException.of("Organization", req.organizationId()));

        PolicyFramework p = PolicyFramework.builder()
                .code(req.code())
                .name(req.name())
                .description(req.description())
                .frameworkCategory(req.frameworkCategory())
                .organization(org)
                .build();

        if (req.controls() != null) {
            for (PolicyControlDto c : req.controls()) {
                p.addControl(PolicyControl.builder()
                        .controlCode(c.controlCode())
                        .assessmentQuestion(c.assessmentQuestion())
                        .build());
            }
        }

        return PolicyMapper.toResponse(policyRepo.save(p));
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "policies",
            key = "T(java.util.Objects).hash(#root.target.currentOrgId(), #framework, #pageable)")
    public Page<PolicyResponse> list(String framework, Pageable pageable) {
        Long orgId = currentOrgId();
        Page<PolicyFramework> page = StringUtils.hasText(framework)
                ? policyRepo.findAllByOrganization_IdAndFrameworkCategoryIgnoreCase(orgId, framework, pageable)
                : policyRepo.findAllByOrganization_Id(orgId, pageable);
        return page.map(PolicyMapper::toResponse);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "policyById", key = "#id")
    public PolicyResponse get(Long id) {
        PolicyFramework p = policyRepo.findById(id)
                .orElseThrow(() -> NotFoundException.of("PolicyFramework", id));
        return PolicyMapper.toResponse(p);
    }

    @Transactional(readOnly = true)
    public List<PolicyFramework> loadAll(List<Long> ids) {
        return policyRepo.findAllById(ids);
    }

    /** Public so cache key SpEL can reach it; not part of the controller surface. */
    public Long currentOrgId() {
        Long org = SecurityContextHolder.get().organizationId();
        return org != null ? org : 0L;
    }
}
