package com.tradeflow.api.membership;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.tradeflow.api.config.SecurityConfig;
import com.tradeflow.api.organization.OrganizationCapability;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MembershipController.class)
@Import({
        SecurityConfig.class,
        MembershipControllerIntegrationTest.JwtTestConfiguration.class
})
class MembershipControllerIntegrationTest {

    private static final String BASE_URL = "/api/v1/memberships";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private MembershipService membershipService;

    private String createToken(String email, String role) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("tradeflow-api")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(1800))
                .subject(email)
                .claim("userId", 1L)
                .claim("role", role)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    @Test
    void getMyMemberships_withoutAuthentication_returnsUnauthorized() throws Exception {
        mockMvc.perform(get(BASE_URL + "/my"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getMyMemberships_withValidJwt_returnsOk() throws Exception {
        OrganizationMembershipResponse response = new OrganizationMembershipResponse(
                100L, 10L, "Acme Corp",
                Set.of(OrganizationCapability.BUYER),
                1L, "Owner", "owner@example.com",
                MembershipRole.OWNER, MembershipStatus.ACTIVE,
                Set.of(OrganizationCapability.BUYER),
                LocalDateTime.of(2026, 11, 18, 10, 0)
        );

        when(membershipService.getMyMemberships("owner@example.com"))
                .thenReturn(List.of(response));

        mockMvc.perform(get(BASE_URL + "/my")
                        .header("Authorization", "Bearer " + createToken("owner@example.com", "BUYER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].organizationId").value(10))
                .andExpect(jsonPath("$[0].membershipRole").value("OWNER"));
    }

    @Test
    void inviteMember_withValidRequest_returnsCreated() throws Exception {
        OrganizationMembershipResponse response = new OrganizationMembershipResponse(
                101L, 10L, "Acme Corp",
                Set.of(OrganizationCapability.BUYER),
                2L, "Invitee", "invitee@example.com",
                MembershipRole.MEMBER, MembershipStatus.INVITED,
                Set.of(OrganizationCapability.BUYER),
                null
        );

        when(membershipService.inviteMember(
                eq(10L),
                any(MembershipInviteRequest.class),
                eq("owner@example.com")
        )).thenReturn(response);

        mockMvc.perform(post(BASE_URL + "/invite")
                        .header("Authorization", "Bearer " + createToken("owner@example.com", "BUYER"))
                        .header("X-Organization-Id", 10L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "invitee@example.com",
                                    "membershipRole": "MEMBER",
                                    "capabilities": ["BUYER"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("INVITED"));
    }

    @Test
    void acceptInvitation_withValidId_returnsOk() throws Exception {
        OrganizationMembershipResponse response = new OrganizationMembershipResponse(
                101L, 10L, "Acme Corp",
                Set.of(OrganizationCapability.BUYER),
                2L, "Invitee", "invitee@example.com",
                MembershipRole.MEMBER, MembershipStatus.ACTIVE,
                Set.of(OrganizationCapability.BUYER),
                LocalDateTime.of(2026, 11, 19, 10, 0)
        );

        when(membershipService.acceptInvitation(101L, "invitee@example.com"))
                .thenReturn(response);

        mockMvc.perform(patch(BASE_URL + "/101/accept")
                        .header("Authorization", "Bearer " + createToken("invitee@example.com", "SUPPLIER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @TestConfiguration
    static class JwtTestConfiguration {

        private static final String TEST_SECRET =
                Base64.getEncoder().encodeToString(
                        "tradeflow-integration-test-secret-key-32"
                                .getBytes(StandardCharsets.UTF_8)
                );

        @Bean
        SecretKey jwtSecretKey() {
            byte[] secretBytes = Base64.getDecoder().decode(TEST_SECRET);
            return new SecretKeySpec(secretBytes, "HmacSHA256");
        }

        @Bean
        JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
            return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
        }
    }
}
