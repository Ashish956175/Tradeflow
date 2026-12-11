package com.tradeflow.api.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai")
@Validated
public class TradeFlowAiController {

    private final TradeFlowAiService aiService;

    public TradeFlowAiController(TradeFlowAiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/quotations/procurement-request/{procurementRequestId}/analyze")
    public QuotationAnalysisResponse analyzeQuotations(
            @PathVariable @Positive Long procurementRequestId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return aiService.analyzeQuotations(
                procurementRequestId,
                jwt.getSubject()
        );
    }

    @PostMapping("/copilot/ask")
    public CopilotAnswerResponse askCopilot(
            @RequestHeader("X-Organization-Id")
            @Positive(message = "Organization ID must be positive")
            Long organizationId,
            @Valid @RequestBody CopilotQuestionRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return aiService.askCopilot(
                organizationId,
                request,
                jwt.getSubject()
        );
    }
}
