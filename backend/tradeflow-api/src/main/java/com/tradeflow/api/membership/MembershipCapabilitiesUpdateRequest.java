package com.tradeflow.api.membership;

import com.tradeflow.api.organization.OrganizationCapability;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record MembershipCapabilitiesUpdateRequest(

        @NotNull(message = "Capabilities set is required")
        Set<OrganizationCapability> capabilities
) {
}
