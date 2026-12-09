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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {

    private static final Long ORG_ID = 10L;
    private static final String OWNER_EMAIL = "owner@tradeflow.test";
    private static final String ADMIN_MEMBER_EMAIL = "org-admin@tradeflow.test";
    private static final String INVITEE_EMAIL = "invitee@tradeflow.test";
    private static final String PLATFORM_ADMIN_EMAIL = "platform-admin@tradeflow.test";

    @Mock
    private OrganizationMembershipRepository membershipRepository;

    @Mock
    private MembershipCapabilityRepository membershipCapabilityRepository;

    @Mock
    private OrganizationCapabilityRepository organizationCapabilityRepository;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MembershipAuthorizationService authorizationService;

    @InjectMocks
    private MembershipService membershipService;

    private Organization organization;
    private User ownerUser;
    private User orgAdminUser;
    private User inviteeUser;
    private User platformAdmin;

    private OrganizationMembership ownerMembership;
    private OrganizationMembership orgAdminMembership;

    @BeforeEach
    void setUp() {
        organization = new Organization();
        organization.setName("Acme Corp");
        organization.setBusinessEmail("acme@tradeflow.test");
        ReflectionTestUtils.setField(organization, "id", ORG_ID);

        ownerUser = new User("Owner", OWNER_EMAIL, "hash", UserRole.BUYER);
        ReflectionTestUtils.setField(ownerUser, "id", 1L);

        orgAdminUser = new User("Org Admin", ADMIN_MEMBER_EMAIL, "hash", UserRole.BUYER);
        ReflectionTestUtils.setField(orgAdminUser, "id", 2L);

        inviteeUser = new User("Invitee", INVITEE_EMAIL, "hash", UserRole.SUPPLIER);
        ReflectionTestUtils.setField(inviteeUser, "id", 3L);

        platformAdmin = new User("Admin", PLATFORM_ADMIN_EMAIL, "hash", UserRole.ADMIN);
        ReflectionTestUtils.setField(platformAdmin, "id", 4L);

        ownerMembership = new OrganizationMembership(
                ownerUser, organization, MembershipRole.OWNER, MembershipStatus.ACTIVE, LocalDateTime.now()
        );
        ReflectionTestUtils.setField(ownerMembership, "id", 100L);

        orgAdminMembership = new OrganizationMembership(
                orgAdminUser, organization, MembershipRole.ADMIN, MembershipStatus.ACTIVE, LocalDateTime.now()
        );
        ReflectionTestUtils.setField(orgAdminMembership, "id", 101L);
    }

    @Test
    void inviteMember_asOwner_shouldCreateInvitedMembershipWithCapabilities() {
        when(authorizationService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(ownerUser);
        when(authorizationService.requireActiveMembership(OWNER_EMAIL, ORG_ID))
                .thenReturn(ownerMembership);
        when(userRepository.findByEmail(INVITEE_EMAIL)).thenReturn(Optional.of(inviteeUser));
        when(membershipRepository.existsByUserIdAndOrganizationId(3L, ORG_ID)).thenReturn(false);
        when(organizationCapabilityRepository.existsByOrganizationIdAndCapability(
                ORG_ID, OrganizationCapability.BUYER
        )).thenReturn(true);
        when(organizationCapabilityRepository.findByOrganizationId(ORG_ID))
                .thenReturn(List.of(
                        new OrganizationCapabilityEntity(organization, OrganizationCapability.BUYER),
                        new OrganizationCapabilityEntity(organization, OrganizationCapability.SUPPLIER)
                ));
        when(membershipRepository.save(any(OrganizationMembership.class)))
                .thenAnswer(invocation -> {
                    OrganizationMembership saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 102L);
                    return saved;
                });

        MembershipInviteRequest request = new MembershipInviteRequest(
                INVITEE_EMAIL,
                MembershipRole.MEMBER,
                Set.of(OrganizationCapability.BUYER)
        );

        OrganizationMembershipResponse response =
                membershipService.inviteMember(ORG_ID, request, OWNER_EMAIL);

        assertEquals(MembershipStatus.INVITED, response.status());
        assertEquals(MembershipRole.MEMBER, response.membershipRole());
        assertEquals(Set.of(OrganizationCapability.BUYER), response.capabilities());
        assertNull(response.joinedAt());
        verify(membershipCapabilityRepository).save(any(MembershipCapability.class));
    }

    @Test
    void inviteMember_asAdminTryingToInviteAdmin_shouldBeForbidden() {
        when(authorizationService.getAuthenticatedUser(ADMIN_MEMBER_EMAIL)).thenReturn(orgAdminUser);
        when(authorizationService.requireActiveMembership(ADMIN_MEMBER_EMAIL, ORG_ID))
                .thenReturn(orgAdminMembership);

        MembershipInviteRequest request = new MembershipInviteRequest(
                INVITEE_EMAIL,
                MembershipRole.ADMIN,
                Set.of(OrganizationCapability.BUYER)
        );

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.inviteMember(ORG_ID, request, ADMIN_MEMBER_EMAIL)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(membershipRepository, never()).save(any());
    }

    @Test
    void acceptInvitation_byTargetUser_shouldActivateMembership() {
        OrganizationMembership invited = new OrganizationMembership(
                inviteeUser, organization, MembershipRole.MEMBER, MembershipStatus.INVITED, null
        );
        ReflectionTestUtils.setField(invited, "id", 105L);

        when(authorizationService.getAuthenticatedUser(INVITEE_EMAIL)).thenReturn(inviteeUser);
        when(membershipRepository.findById(105L)).thenReturn(Optional.of(invited));
        when(membershipRepository.save(invited)).thenReturn(invited);
        when(organizationCapabilityRepository.findByOrganizationId(ORG_ID)).thenReturn(List.of());
        when(membershipCapabilityRepository.findByMembershipId(105L)).thenReturn(List.of());

        OrganizationMembershipResponse response =
                membershipService.acceptInvitation(105L, INVITEE_EMAIL);

        assertEquals(MembershipStatus.ACTIVE, response.status());
        assertNotNull(response.joinedAt());
    }

    @Test
    void acceptInvitation_byDifferentUser_shouldBeForbidden() {
        OrganizationMembership invited = new OrganizationMembership(
                inviteeUser, organization, MembershipRole.MEMBER, MembershipStatus.INVITED, null
        );
        ReflectionTestUtils.setField(invited, "id", 105L);

        when(authorizationService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(ownerUser);
        when(membershipRepository.findById(105L)).thenReturn(Optional.of(invited));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.acceptInvitation(105L, OWNER_EMAIL)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void suspendMembership_ofOwner_shouldBeForbidden() {
        when(authorizationService.getAuthenticatedUser(ADMIN_MEMBER_EMAIL)).thenReturn(orgAdminUser);
        when(membershipRepository.findById(100L)).thenReturn(Optional.of(ownerMembership));
        when(authorizationService.requireActiveMembership(ADMIN_MEMBER_EMAIL, ORG_ID))
                .thenReturn(orgAdminMembership);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.suspendMembership(100L, ADMIN_MEMBER_EMAIL)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void updateMembershipCapabilities_shouldReplaceExplicitCapabilities() {
        OrganizationMembership member = new OrganizationMembership(
                inviteeUser, organization, MembershipRole.MEMBER, MembershipStatus.ACTIVE, LocalDateTime.now()
        );
        ReflectionTestUtils.setField(member, "id", 106L);

        when(authorizationService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(ownerUser);
        when(membershipRepository.findById(106L)).thenReturn(Optional.of(member));
        when(authorizationService.requireActiveMembership(OWNER_EMAIL, ORG_ID))
                .thenReturn(ownerMembership);
        when(organizationCapabilityRepository.existsByOrganizationIdAndCapability(
                ORG_ID, OrganizationCapability.SUPPLIER
        )).thenReturn(true);
        when(organizationCapabilityRepository.findByOrganizationId(ORG_ID))
                .thenReturn(List.of(
                        new OrganizationCapabilityEntity(organization, OrganizationCapability.BUYER),
                        new OrganizationCapabilityEntity(organization, OrganizationCapability.SUPPLIER)
                ));

        MembershipCapabilitiesUpdateRequest request =
                new MembershipCapabilitiesUpdateRequest(Set.of(OrganizationCapability.SUPPLIER));

        OrganizationMembershipResponse response =
                membershipService.updateMembershipCapabilities(106L, request, OWNER_EMAIL);

        assertEquals(Set.of(OrganizationCapability.SUPPLIER), response.capabilities());
        verify(membershipCapabilityRepository).deleteByMembershipId(106L);
        verify(membershipCapabilityRepository).save(any(MembershipCapability.class));
    }

    @Test
    void getMyMemberships_forOwner_shouldInheritOrgCapabilities() {
        when(authorizationService.getAuthenticatedUser(OWNER_EMAIL)).thenReturn(ownerUser);
        when(membershipRepository.findByUserId(1L)).thenReturn(List.of(ownerMembership));
        when(organizationCapabilityRepository.findByOrganizationId(ORG_ID))
                .thenReturn(List.of(
                        new OrganizationCapabilityEntity(organization, OrganizationCapability.BUYER),
                        new OrganizationCapabilityEntity(organization, OrganizationCapability.SUPPLIER)
                ));

        List<OrganizationMembershipResponse> result =
                membershipService.getMyMemberships(OWNER_EMAIL);

        assertEquals(1, result.size());
        assertEquals(
                Set.of(OrganizationCapability.BUYER, OrganizationCapability.SUPPLIER),
                result.get(0).capabilities()
        );
    }
}
