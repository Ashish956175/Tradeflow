package com.tradeflow.api.membership;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/memberships")
@Validated
public class MembershipController {

    private final MembershipService membershipService;

    public MembershipController(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @GetMapping("/my")
    public List<OrganizationMembershipResponse> getMyMemberships(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.getMyMemberships(jwt.getSubject());
    }

    @GetMapping("/organization/{organizationId}")
    public List<OrganizationMembershipResponse> getOrganizationMemberships(
            @PathVariable @Positive Long organizationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.getOrganizationMemberships(
                organizationId,
                jwt.getSubject()
        );
    }

    @PostMapping("/invite")
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationMembershipResponse inviteMember(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @Valid @RequestBody MembershipInviteRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.inviteMember(
                organizationId,
                request,
                jwt.getSubject()
        );
    }

    @PatchMapping("/{membershipId}/accept")
    public OrganizationMembershipResponse acceptInvitation(
            @PathVariable @Positive Long membershipId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.acceptInvitation(
                membershipId,
                jwt.getSubject()
        );
    }

    @PatchMapping("/{membershipId}/suspend")
    public OrganizationMembershipResponse suspendMembership(
            @PathVariable @Positive Long membershipId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.suspendMembership(
                membershipId,
                jwt.getSubject()
        );
    }

    @PatchMapping("/{membershipId}/activate")
    public OrganizationMembershipResponse activateMembership(
            @PathVariable @Positive Long membershipId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.activateMembership(
                membershipId,
                jwt.getSubject()
        );
    }

    @PatchMapping("/{membershipId}/role")
    public OrganizationMembershipResponse updateMembershipRole(
            @PathVariable @Positive Long membershipId,
            @Valid @RequestBody MembershipRoleUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.updateMembershipRole(
                membershipId,
                request,
                jwt.getSubject()
        );
    }

    @PutMapping("/{membershipId}/capabilities")
    public OrganizationMembershipResponse updateMembershipCapabilities(
            @PathVariable @Positive Long membershipId,
            @Valid @RequestBody MembershipCapabilitiesUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return membershipService.updateMembershipCapabilities(
                membershipId,
                request,
                jwt.getSubject()
        );
    }
}
