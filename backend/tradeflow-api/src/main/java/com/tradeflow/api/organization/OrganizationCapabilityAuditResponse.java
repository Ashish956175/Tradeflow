package com.tradeflow.api.organization;

import java.time.LocalDateTime;

public record OrganizationCapabilityAuditResponse(
        Long id,
        Long organizationId,
        OrganizationCapability capability,
        OrganizationCapabilityAction action,
        Long changedByUserId,
        String changedByEmail,
        String reason,
        LocalDateTime createdAt
) {

    public static OrganizationCapabilityAuditResponse from(
            OrganizationCapabilityAudit audit
    ) {
        return new OrganizationCapabilityAuditResponse(
                audit.getId(),
                audit.getOrganization().getId(),
                audit.getCapability(),
                audit.getAction(),
                audit.getChangedBy() != null ? audit.getChangedBy().getId() : null,
                audit.getChangedBy() != null ? audit.getChangedBy().getEmail() : null,
                audit.getReason(),
                audit.getCreatedAt()
        );
    }
}
