package com.tradeflow.api.organization;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrganizationCapabilityUpdateRequest(

        @NotNull(message = "Capability is required")
        OrganizationCapability capability,

        @NotNull(message = "Capability action is required")
        OrganizationCapabilityAction action,

        @Size(max = 500, message = "Reason cannot exceed 500 characters")
        String reason
) {
}
