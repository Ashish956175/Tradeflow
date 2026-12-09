package com.tradeflow.api.payment;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.tradeflow.api.config.SecurityConfig;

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

@WebMvcTest(PaymentController.class)
@Import({
        SecurityConfig.class,
        PaymentControllerIntegrationTest.JwtTestConfiguration.class
})
class PaymentControllerIntegrationTest {

    private static final String BASE_URL = "/api/v1/payments";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private PaymentService paymentService;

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
    void createPayment_allowsAuthenticatedUserWithSupplierJwtRoleToReachService()
            throws Exception {
        PaymentResponse response = new PaymentResponse(
                10L, 1L, new BigDecimal("500.00"),
                PaymentStatus.PENDING, "BANK_TRANSFER", null,
                LocalDateTime.of(2026, 11, 19, 10, 0),
                LocalDateTime.of(2026, 11, 19, 10, 0)
        );

        when(paymentService.createPayment(
                any(PaymentRequest.class),
                eq("dual-cap@example.com")
        )).thenReturn(response);

        mockMvc.perform(post(BASE_URL)
                        .header("Authorization", "Bearer " + createToken("dual-cap@example.com", "SUPPLIER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "purchaseOrderId": 1,
                                    "paymentMethod": "BANK_TRANSFER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getOrganizationPayments_returnsScopedList() throws Exception {
        when(paymentService.getOrganizationPayments(
                10L, PaymentStatus.COMPLETED, "buyer@example.com"
        )).thenReturn(List.of());

        mockMvc.perform(get(BASE_URL + "/my")
                        .header("Authorization", "Bearer " + createToken("buyer@example.com", "BUYER"))
                        .header("X-Organization-Id", 10L)
                        .param("status", "COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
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
