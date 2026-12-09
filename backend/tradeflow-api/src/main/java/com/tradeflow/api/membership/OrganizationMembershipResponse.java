package com.tradeflow.api.membership;

import com.tradeflow.api.organization.OrganizationCapability;

import java.time.LocalDateTime;
import java.util.Set;

public record OrganizationMembershipResponse(
        Long membershipId,
        Long organizationId,
        String organizationName,
        Set<OrganizationCapability> organizationCapabilities,
        Long userId,
        String userName,
        String userEmail,
        MembershipRole membershipRole,
        MembershipStatus status,
        Set<OrganizationCapability> capabilities,
        LocalDateTime joinedAt
) {
}
