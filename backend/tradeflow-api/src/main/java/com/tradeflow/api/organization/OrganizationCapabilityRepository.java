package com.tradeflow.api.organization;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationCapabilityRepository
        extends JpaRepository<OrganizationCapabilityEntity, Long> {

    List<OrganizationCapabilityEntity> findByOrganizationId(Long organizationId);

    Optional<OrganizationCapabilityEntity> findByOrganizationIdAndCapability(
            Long organizationId,
            OrganizationCapability capability
    );

    boolean existsByOrganizationIdAndCapability(
            Long organizationId,
            OrganizationCapability capability
    );
}
