package com.example.cams.controller;

import com.example.cams.domain.entity.Organization;
import com.example.cams.dto.organization.OrganizationRequest;
import com.example.cams.dto.organization.OrganizationResponse;
import com.example.cams.repository.OrganizationRepository;
import com.example.cams.security.Roles;
import com.example.cams.security.SecurityContextHolder;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final OrganizationRepository orgRepo;

    public OrganizationController(OrganizationRepository orgRepo) {
        this.orgRepo = orgRepo;
    }

    @PostMapping
    public ResponseEntity<OrganizationResponse> create(@Valid @RequestBody OrganizationRequest body) {
        SecurityContextHolder.requireRole(Roles.ADMIN);
        Organization saved = orgRepo.save(
                Organization.builder()
                        .name(body.name())
                        .description(body.description())
                        .build()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new OrganizationResponse(saved.getId(), saved.getName(), saved.getDescription()));
    }
}
