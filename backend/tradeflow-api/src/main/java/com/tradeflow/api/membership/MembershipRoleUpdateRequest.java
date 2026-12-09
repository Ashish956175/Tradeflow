package com.tradeflow.api.membership;

import jakarta.validation.constraints.NotNull;

public record MembershipRoleUpdateRequest(

        @NotNull(message = "Membership role is required")
        MembershipRole membershipRole
) {
}
