package com.tradeflow.api.organization;

import com.tradeflow.api.membership.MembershipRole;
import com.tradeflow.api.membership.MembershipStatus;

import java.time.LocalDateTime;
import java.util.Set;

public record OrganizationSummaryResponse(
        Long organizationId,
        String name,
        String businessEmail,
        String phone,
        String address,
        MembershipRole membershipRole,
        MembershipStatus membershipStatus,
        Set<OrganizationCapability> organizationCapabilities,
        Set<OrganizationCapability> memberCapabilities,
        LocalDateTime joinedAt
) {
}
