package com.tradeflow.api.membership;

import com.tradeflow.api.organization.Organization;
import com.tradeflow.api.organization.OrganizationCapability;
import com.tradeflow.api.organization.OrganizationCapabilityEntity;
import com.tradeflow.api.organization.OrganizationCapabilityRepository;
import com.tradeflow.api.organization.OrganizationRepository;
import com.tradeflow.api.security.MembershipAuthorizationService;
import com.tradeflow.api.user.User;
import com.tradeflow.api.user.UserRepository;
import com.tradeflow.api.user.UserRole;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class MembershipService {

    private final OrganizationMembershipRepository membershipRepository;
    private final MembershipCapabilityRepository membershipCapabilityRepository;
    private final OrganizationCapabilityRepository organizationCapabilityRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final MembershipAuthorizationService authorizationService;

    public MembershipService(
            OrganizationMembershipRepository membershipRepository,
            MembershipCapabilityRepository membershipCapabilityRepository,
            OrganizationCapabilityRepository organizationCapabilityRepository,
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            MembershipAuthorizationService authorizationService
    ) {
        this.membershipRepository = membershipRepository;
        this.membershipCapabilityRepository = membershipCapabilityRepository;
        this.organizationCapabilityRepository = organizationCapabilityRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public List<OrganizationMembershipResponse> getMyMemberships(
            String authenticatedEmail
    ) {
        User user = authorizationService.getAuthenticatedUser(authenticatedEmail);

        return membershipRepository.findByUserId(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrganizationMembershipResponse> getOrganizationMemberships(
            Long organizationId,
            String authenticatedEmail
    ) {
        if (organizationId == null || organizationId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid organization ID is required"
            );
        }

        User actor = authorizationService.getAuthenticatedUser(authenticatedEmail);

        if (!organizationRepository.existsById(organizationId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Organization not found"
            );
        }

        if (actor.getRole() != UserRole.ADMIN) {
            requireActiveOwnerOrAdmin(authenticatedEmail, organizationId);
        }

        return membershipRepository.findByOrganizationId(organizationId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public OrganizationMembershipResponse inviteMember(
            Long organizationId,
            MembershipInviteRequest request,
            String authenticatedEmail
    ) {
        User actor = authorizationService.getAuthenticatedUser(authenticatedEmail);
        rejectPlatformAdmin(actor);

        OrganizationMembership actorMembership =
                requireActiveOwnerOrAdmin(authenticatedEmail, organizationId);

        if (request.membershipRole() == MembershipRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot invite a user with OWNER role"
            );
        }

        if (request.membershipRole() == MembershipRole.ADMIN
                && actorMembership.getMembershipRole() != MembershipRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only an organization OWNER can invite ADMIN members"
            );
        }

        String normalizedTargetEmail =
                request.email().trim().toLowerCase(Locale.ROOT);

        User targetUser = userRepository.findByEmail(normalizedTargetEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        if (targetUser.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Platform administrators cannot be added to organizations"
            );
        }

        if (membershipRepository.existsByUserIdAndOrganizationId(
                targetUser.getId(),
                organizationId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "User already has a membership in this organization"
            );
        }

        Set<OrganizationCapability> requestedCapabilities =
                normalizeCapabilities(request.capabilities());

        validateCapabilitiesEnabledForOrganization(
                organizationId,
                requestedCapabilities
        );

        Organization organization = actorMembership.getOrganization();

        OrganizationMembership membership = membershipRepository.save(
                new OrganizationMembership(
                        targetUser,
                        organization,
                        request.membershipRole(),
                        MembershipStatus.INVITED,
                        null
                )
        );

        for (OrganizationCapability capability : requestedCapabilities) {
            membershipCapabilityRepository.save(
                    new MembershipCapability(membership, capability)
            );
        }

        return toResponse(membership, requestedCapabilities);
    }

    @Transactional
    public OrganizationMembershipResponse acceptInvitation(
            Long membershipId,
            String authenticatedEmail
    ) {
        User actor = authorizationService.getAuthenticatedUser(authenticatedEmail);
        rejectPlatformAdmin(actor);

        OrganizationMembership membership = findMembership(membershipId);

        if (!membership.getUser().getId().equals(actor.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only accept your own organization invitation"
            );
        }

        if (membership.getStatus() != MembershipStatus.INVITED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only invited memberships can be accepted"
            );
        }

        membership.activate();
        OrganizationMembership saved = membershipRepository.save(membership);

        return toResponse(saved);
    }

    @Transactional
    public OrganizationMembershipResponse suspendMembership(
            Long membershipId,
            String authenticatedEmail
    ) {
        User actor = authorizationService.getAuthenticatedUser(authenticatedEmail);
        rejectPlatformAdmin(actor);

        OrganizationMembership target = findMembership(membershipId);
        OrganizationMembership actorMembership = requireActiveOwnerOrAdmin(
                authenticatedEmail,
                target.getOrganization().getId()
        );

        enforceRoleHierarchy(actorMembership, target, "suspend");

        if (target.getStatus() == MembershipStatus.SUSPENDED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Membership is already suspended"
            );
        }

        target.suspend();
        OrganizationMembership saved = membershipRepository.save(target);

        return toResponse(saved);
    }

    @Transactional
    public OrganizationMembershipResponse activateMembership(
            Long membershipId,
            String authenticatedEmail
    ) {
        User actor = authorizationService.getAuthenticatedUser(authenticatedEmail);
        rejectPlatformAdmin(actor);

        OrganizationMembership target = findMembership(membershipId);
        OrganizationMembership actorMembership = requireActiveOwnerOrAdmin(
                authenticatedEmail,
                target.getOrganization().getId()
        );

        enforceRoleHierarchy(actorMembership, target, "activate");

        if (target.getStatus() != MembershipStatus.SUSPENDED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only suspended memberships can be activated"
            );
        }

        target.activate();
        OrganizationMembership saved = membershipRepository.save(target);

        return toResponse(saved);
    }

    @Transactional
    public OrganizationMembershipResponse updateMembershipRole(
            Long membershipId,
            MembershipRoleUpdateRequest request,
            String authenticatedEmail
    ) {
        User actor = authorizationService.getAuthenticatedUser(authenticatedEmail);
        rejectPlatformAdmin(actor);

        OrganizationMembership target = findMembership(membershipId);
        authorizationService.requireMembershipRole(
                authenticatedEmail,
                target.getOrganization().getId(),
                MembershipRole.OWNER
        );

        if (target.getMembershipRole() == MembershipRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Cannot change the organization owner's role"
            );
        }

        if (request.membershipRole() == MembershipRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot assign OWNER role through membership update"
            );
        }

        target.changeRole(request.membershipRole());
        OrganizationMembership saved = membershipRepository.save(target);

        return toResponse(saved);
    }

    @Transactional
    public OrganizationMembershipResponse updateMembershipCapabilities(
            Long membershipId,
            MembershipCapabilitiesUpdateRequest request,
            String authenticatedEmail
    ) {
        User actor = authorizationService.getAuthenticatedUser(authenticatedEmail);
        rejectPlatformAdmin(actor);

        OrganizationMembership target = findMembership(membershipId);
        OrganizationMembership actorMembership = requireActiveOwnerOrAdmin(
                authenticatedEmail,
                target.getOrganization().getId()
        );

        enforceRoleHierarchy(actorMembership, target, "update capabilities for");

        Set<OrganizationCapability> requestedCapabilities =
                normalizeCapabilities(request.capabilities());

        validateCapabilitiesEnabledForOrganization(
                target.getOrganization().getId(),
                requestedCapabilities
        );

        membershipCapabilityRepository.deleteByMembershipId(target.getId());
        membershipCapabilityRepository.flush();

        for (OrganizationCapability capability : requestedCapabilities) {
            membershipCapabilityRepository.save(
                    new MembershipCapability(target, capability)
            );
        }

        return toResponse(target, requestedCapabilities);
    }

    private OrganizationMembership findMembership(Long membershipId) {
        return membershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Organization membership not found"
                ));
    }

    private OrganizationMembership requireActiveOwnerOrAdmin(
            String email,
            Long organizationId
    ) {
        OrganizationMembership membership =
                authorizationService.requireActiveMembership(email, organizationId);

        if (membership.getMembershipRole() != MembershipRole.OWNER
                && membership.getMembershipRole() != MembershipRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Organization OWNER or ADMIN role is required"
            );
        }

        return membership;
    }

    private void enforceRoleHierarchy(
            OrganizationMembership actorMembership,
            OrganizationMembership target,
            String action
    ) {
        if (target.getMembershipRole() == MembershipRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Cannot " + action + " the organization OWNER"
            );
        }

        if (target.getMembershipRole() == MembershipRole.ADMIN
                && actorMembership.getMembershipRole() != MembershipRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only an organization OWNER can " + action + " an ADMIN member"
            );
        }
    }

    private void validateCapabilitiesEnabledForOrganization(
            Long organizationId,
            Set<OrganizationCapability> requestedCapabilities
    ) {
        for (OrganizationCapability capability : requestedCapabilities) {
            boolean enabled = organizationCapabilityRepository
                    .existsByOrganizationIdAndCapability(organizationId, capability);

            if (!enabled) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Organization does not have capability enabled: " + capability
                );
            }
        }
    }

    private Set<OrganizationCapability> normalizeCapabilities(
            Set<OrganizationCapability> capabilities
    ) {
        if (capabilities == null || capabilities.isEmpty()) {
            return Set.of();
        }

        return EnumSet.copyOf(capabilities);
    }

    private void rejectPlatformAdmin(User user) {
        if (user.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Platform administrators cannot manage organization memberships"
            );
        }
    }

    private OrganizationMembershipResponse toResponse(
            OrganizationMembership membership
    ) {
        Set<OrganizationCapability> orgCapabilities =
                getOrganizationCapabilities(membership.getOrganization().getId());

        Set<OrganizationCapability> memberCapabilities =
                membership.getMembershipRole() == MembershipRole.OWNER
                        ? orgCapabilities
                        : membershipCapabilityRepository
                                .findByMembershipId(membership.getId())
                                .stream()
                                .map(MembershipCapability::getCapability)
                                .collect(Collectors.toSet());

        return new OrganizationMembershipResponse(
                membership.getId(),
                membership.getOrganization().getId(),
                membership.getOrganization().getName(),
                orgCapabilities,
                membership.getUser().getId(),
                membership.getUser().getFullName(),
                membership.getUser().getEmail(),
                membership.getMembershipRole(),
                membership.getStatus(),
                memberCapabilities,
                membership.getJoinedAt()
        );
    }

    private OrganizationMembershipResponse toResponse(
            OrganizationMembership membership,
            Set<OrganizationCapability> explicitCapabilities
    ) {
        Set<OrganizationCapability> orgCapabilities =
                getOrganizationCapabilities(membership.getOrganization().getId());

        Set<OrganizationCapability> effectiveCapabilities =
                membership.getMembershipRole() == MembershipRole.OWNER
                        ? orgCapabilities
                        : explicitCapabilities;

        return new OrganizationMembershipResponse(
                membership.getId(),
                membership.getOrganization().getId(),
                membership.getOrganization().getName(),
                orgCapabilities,
                membership.getUser().getId(),
                membership.getUser().getFullName(),
                membership.getUser().getEmail(),
                membership.getMembershipRole(),
                membership.getStatus(),
                effectiveCapabilities,
                membership.getJoinedAt()
        );
    }

    private Set<OrganizationCapability> getOrganizationCapabilities(Long organizationId) {
        return organizationCapabilityRepository
                .findByOrganizationId(organizationId)
                .stream()
                .map(OrganizationCapabilityEntity::getCapability)
                .collect(Collectors.toSet());
    }
}
