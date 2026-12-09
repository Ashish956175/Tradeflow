package com.tradeflow.api.membership;

import com.tradeflow.api.organization.OrganizationCapability;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record MembershipInviteRequest(

        @NotBlank(message = "User email is required")
        @Email(message = "Enter a valid user email")
        @Size(max = 150, message = "Email cannot exceed 150 characters")
        String email,

        @NotNull(message = "Membership role is required")
        MembershipRole membershipRole,

        Set<OrganizationCapability> capabilities
) {
}
