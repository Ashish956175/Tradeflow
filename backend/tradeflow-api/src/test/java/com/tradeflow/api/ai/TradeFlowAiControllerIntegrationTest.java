package com.tradeflow.api.ai;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.tradeflow.api.config.SecurityConfig;
import com.tradeflow.api.quotation.QuotationComparisonResponse;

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
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TradeFlowAiController.class)
@Import({
        SecurityConfig.class,
        TradeFlowAiControllerIntegrationTest.JwtTestConfiguration.class
})
class TradeFlowAiControllerIntegrationTest {

    private static final String BASE_URL = "/api/v1/ai";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private TradeFlowAiService aiService;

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
    void analyzeQuotations_withoutAuthentication_returnsUnauthorized()
            throws Exception {
        mockMvc.perform(post(BASE_URL + "/quotations/procurement-request/1/analyze"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void analyzeQuotations_withValidJwt_returnsOk() throws Exception {
        QuotationComparisonResponse comparison = new QuotationComparisonResponse(
                1L, 2L, "Safety Gloves", 100, new BigDecimal("100.00"),
                LocalDate.of(2026, 12, 20), 1, 10L, 10L, List.of()
        );
        QuotationAnalysisAiDraft insights = new QuotationAnalysisAiDraft(
                "Recommended quotation 10.",
                10L,
                "Lowest price and on-time delivery.",
                List.of("No delivery trade-off"),
                List.of()
        );

        when(aiService.analyzeQuotations(1L, "buyer@example.com"))
                .thenReturn(new QuotationAnalysisResponse(
                        true,
                        TradeFlowAiService.ADVISORY_DISCLAIMER,
                        comparison,
                        insights
                ));

        mockMvc.perform(post(BASE_URL + "/quotations/procurement-request/1/analyze")
                        .header("Authorization", "Bearer " + createToken("buyer@example.com", "BUYER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiGenerated").value(true))
                .andExpect(jsonPath("$.aiInsights.recommendedQuotationId").value(10));
    }

    @Test
    void askCopilot_withBlankQuestion_returnsBadRequest() throws Exception {
        mockMvc.perform(post(BASE_URL + "/copilot/ask")
                        .header("Authorization", "Bearer " + createToken("buyer@example.com", "BUYER"))
                        .header("X-Organization-Id", 10L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "question": ""
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void askCopilot_withValidRequest_returnsOk() throws Exception {
        when(aiService.askCopilot(
                eq(10L),
                any(CopilotQuestionRequest.class),
                eq("buyer@example.com")
        )).thenReturn(new CopilotAnswerResponse(
                10L,
                "Which products are low in stock?",
                "1 product is low in stock.",
                true,
                TradeFlowAiService.ADVISORY_DISCLAIMER
        ));

        mockMvc.perform(post(BASE_URL + "/copilot/ask")
                        .header("Authorization", "Bearer " + createToken("buyer@example.com", "BUYER"))
                        .header("X-Organization-Id", 10L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "question": "Which products are low in stock?"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizationId").value(10))
                .andExpect(jsonPath("$.aiGenerated").value(true))
                .andExpect(jsonPath("$.answer").value("1 product is low in stock."));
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
