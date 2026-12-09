package com.tradeflow.api.inventory;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.tradeflow.api.config.SecurityConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrganizationInventoryController.class)
@Import({
        SecurityConfig.class,
        OrganizationInventoryControllerIntegrationTest.JwtTestConfiguration.class
})
class OrganizationInventoryControllerIntegrationTest {

    private static final String BASE_URL = "/api/v1/organization-inventory";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private OrganizationInventoryService organizationInventoryService;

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
    void stockIn_withoutAuthentication_returnsUnauthorized() throws Exception {
        mockMvc.perform(post(BASE_URL + "/stock-in")
                        .header("X-Organization-Id", 10L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": 1,
                                    "quantity": 10,
                                    "unitCost": 25.5000,
                                    "reason": "Initial stock"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void stockIn_withNonPositiveOrganizationHeader_returnsBadRequest()
            throws Exception {
        mockMvc.perform(post(BASE_URL + "/stock-in")
                        .header("Authorization", "Bearer " + createToken("supplier@example.com", "SUPPLIER"))
                        .header("X-Organization-Id", 0L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": 1,
                                    "quantity": 10,
                                    "unitCost": 25.5000,
                                    "reason": "Initial stock"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void stockIn_withValidRequest_returnsOk() throws Exception {
        OrganizationInventoryResponse response = new OrganizationInventoryResponse(
                1L, 10L, 1L, "Gloves", "TF-01", "PAIR",
                10, 0, 10, 5,
                new BigDecimal("25.5000"),
                new BigDecimal("255.0000"),
                LocalDateTime.of(2026, 11, 15, 10, 0)
        );

        when(organizationInventoryService.stockIn(
                eq(10L),
                any(OrganizationStockInRequest.class),
                eq("supplier@example.com")
        )).thenReturn(response);

        mockMvc.perform(post(BASE_URL + "/stock-in")
                        .header("Authorization", "Bearer " + createToken("supplier@example.com", "SUPPLIER"))
                        .header("X-Organization-Id", 10L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": 1,
                                    "quantity": 10,
                                    "unitCost": 25.5000,
                                    "reason": "Initial stock"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(10))
                .andExpect(jsonPath("$.onHandQuantity").value(10))
                .andExpect(jsonPath("$.availableQuantity").value(10));
    }

    @Test
    void adjustStock_withZeroAdjustment_returnsBadRequest() throws Exception {
        mockMvc.perform(post(BASE_URL + "/adjust")
                        .header("Authorization", "Bearer " + createToken("supplier@example.com", "SUPPLIER"))
                        .header("X-Organization-Id", 10L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": 1,
                                    "adjustmentQuantity": 0,
                                    "reason": "Invalid zero"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getInventoryItems_returnsPagedResponse() throws Exception {
        when(organizationInventoryService.getInventoryItems(
                10L, 0, 10, "id", "asc", null, "buyer@example.com"
        )).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get(BASE_URL)
                        .header("Authorization", "Bearer " + createToken("buyer@example.com", "BUYER"))
                        .header("X-Organization-Id", 10L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void getSummary_returnsSummaryMetrics() throws Exception {
        when(organizationInventoryService.getInventorySummary(
                10L, "buyer@example.com"
        )).thenReturn(new OrganizationInventorySummaryResponse(
                2L, 100L, 20L, 80L, 1L, 0L, 1L, new BigDecimal("1500.0000")
        ));

        mockMvc.perform(get(BASE_URL + "/summary")
                        .header("Authorization", "Bearer " + createToken("buyer@example.com", "BUYER"))
                        .header("X-Organization-Id", 10L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProducts").value(2))
                .andExpect(jsonPath("$.totalAvailableUnits").value(80));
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
