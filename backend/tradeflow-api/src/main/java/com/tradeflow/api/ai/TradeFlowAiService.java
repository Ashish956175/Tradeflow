package com.tradeflow.api.ai;

import com.tradeflow.api.organization.OrganizationCapability;
import com.tradeflow.api.quotation.QuotationComparisonItemResponse;
import com.tradeflow.api.quotation.QuotationComparisonResponse;
import com.tradeflow.api.quotation.QuotationService;
import com.tradeflow.api.security.MembershipAuthorizationService;
import com.tradeflow.api.user.User;
import com.tradeflow.api.user.UserRole;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TradeFlowAiService {

    private static final Logger logger =
            LoggerFactory.getLogger(TradeFlowAiService.class);

    static final String ADVISORY_DISCLAIMER =
            "AI-generated insights are advisory only. Verified pricing, quantities, "
                    + "and delivery metrics come from deterministic TradeFlow data.";

    private final QuotationService quotationService;
    private final MembershipAuthorizationService authorizationService;
    private final TradeFlowAiTools aiTools;
    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private final String chatModelType;
    private final String apiKey;

    public TradeFlowAiService(
            QuotationService quotationService,
            MembershipAuthorizationService authorizationService,
            TradeFlowAiTools aiTools,
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
            @Value("${spring.ai.model.chat:none}") String chatModelType,
            @Value("${spring.ai.openai.api-key:}") String apiKey
    ) {
        this.quotationService = quotationService;
        this.authorizationService = authorizationService;
        this.aiTools = aiTools;
        this.chatClientBuilderProvider = chatClientBuilderProvider;
        this.chatModelType = chatModelType;
        this.apiKey = apiKey;
    }

    public QuotationAnalysisResponse analyzeQuotations(
            Long procurementRequestId,
            String authenticatedEmail
    ) {
        QuotationComparisonResponse comparison =
                quotationService.compareQuotations(
                        procurementRequestId,
                        authenticatedEmail
                );

        if (comparison.quotations().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No quotations are available to analyze for this procurement request"
            );
        }

        ChatClient chatClient = buildChatClientOrThrow();

        String comparisonSummary = formatComparisonPrompt(comparison);

        QuotationAnalysisAiDraft rawDraft;
        try {
            rawDraft = chatClient.prompt()
                    .system("""
                            You are TradeFlow Copilot, a B2B procurement analyst.
                            Analyze ONLY the verified quotation comparison data provided by the user.
                            Do NOT invent prices, dates, quantities, or quotation IDs.
                            Identify trade-offs between price, delivery speed, and quantity coverage,
                            and highlight any missing information or commercial risks.
                            """)
                    .user(comparisonSummary)
                    .call()
                    .entity(QuotationAnalysisAiDraft.class);
        } catch (Exception exception) {
            logger.warn(
                    "AI quotation analysis failed for procurement request {}: {}",
                    procurementRequestId,
                    exception.getMessage()
            );
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI quotation analysis is temporarily unavailable"
            );
        }

        QuotationAnalysisAiDraft validatedDraft =
                validateAndSanitizeDraft(rawDraft, comparison);

        return new QuotationAnalysisResponse(
                true,
                ADVISORY_DISCLAIMER,
                comparison,
                validatedDraft
        );
    }

    public CopilotAnswerResponse askCopilot(
            Long organizationId,
            CopilotQuestionRequest request,
            String authenticatedEmail
    ) {
        User user = authorizationService.getAuthenticatedUser(authenticatedEmail);

        if (user.getRole() == UserRole.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Platform administrators cannot invoke organization-scoped copilot queries"
            );
        }

        authorizationService.requireAnyOrganizationCapability(
                authenticatedEmail,
                organizationId,
                OrganizationCapability.BUYER,
                OrganizationCapability.SUPPLIER
        );

        ChatClient chatClient = buildChatClientOrThrow();

        String answer;
        try {
            answer = chatClient.prompt()
                    .system("""
                            You are TradeFlow Copilot, a helpful B2B procurement and inventory assistant.
                            Use the provided read-only tools to inspect verified data for the user's active organization.
                            Never fabricate numbers, order IDs, supplier names, or stock counts.
                            If a tool returns no data or cannot answer the question, state that clearly.
                            Keep answers concise and grounded in the tool output.
                            """)
                    .tools(aiTools)
                    .toolContext(Map.of(
                            TradeFlowAiTools.CONTEXT_EMAIL, authenticatedEmail,
                            TradeFlowAiTools.CONTEXT_ORG_ID, organizationId
                    ))
                    .user(request.question().trim())
                    .call()
                    .content();
        } catch (Exception exception) {
            logger.warn(
                    "AI copilot query failed for organization {}: {}",
                    organizationId,
                    exception.getMessage()
            );
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "TradeFlow AI Copilot is temporarily unavailable"
            );
        }

        if (answer == null || answer.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "TradeFlow AI Copilot returned an empty response"
            );
        }

        return new CopilotAnswerResponse(
                organizationId,
                request.question().trim(),
                answer.trim(),
                true,
                ADVISORY_DISCLAIMER
        );
    }

    private ChatClient buildChatClientOrThrow() {
        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();

        if ("none".equalsIgnoreCase(chatModelType)
                || apiKey == null
                || apiKey.isBlank()
                || builder == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "TradeFlow AI Copilot is not configured. Set SPRING_AI_MODEL_CHAT=openai and AI_API_KEY."
            );
        }

        return builder.build();
    }

    private QuotationAnalysisAiDraft validateAndSanitizeDraft(
            QuotationAnalysisAiDraft draft,
            QuotationComparisonResponse comparison
    ) {
        if (draft == null || draft.executiveSummary() == null
                || draft.executiveSummary().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "AI quotation analysis returned an invalid response"
            );
        }

        Set<Long> validQuotationIds = comparison.quotations().stream()
                .map(QuotationComparisonItemResponse::quotationId)
                .collect(Collectors.toSet());

        Long safeRecommendedId = draft.recommendedQuotationId() != null
                && validQuotationIds.contains(draft.recommendedQuotationId())
                ? draft.recommendedQuotationId()
                : null;

        List<String> safeTradeOffs = draft.priceVsDeliveryTradeOffs() != null
                ? draft.priceVsDeliveryTradeOffs()
                : List.of();

        List<String> safeRisks = draft.missingInformationAndRisks() != null
                ? draft.missingInformationAndRisks()
                : List.of();

        return new QuotationAnalysisAiDraft(
                draft.executiveSummary().trim(),
                safeRecommendedId,
                draft.recommendationRationale() != null
                        ? draft.recommendationRationale().trim()
                        : null,
                safeTradeOffs,
                safeRisks
        );
    }

    private String formatComparisonPrompt(QuotationComparisonResponse comparison) {
        StringBuilder builder = new StringBuilder();
        builder.append("Procurement Request ID: ").append(comparison.procurementRequestId()).append("\n");
        builder.append("Product: ").append(comparison.productName())
                .append(" (ID ").append(comparison.productId()).append(")\n");
        builder.append("Requested Quantity: ").append(comparison.requestedQuantity()).append("\n");
        builder.append("Target Unit Price: ").append(comparison.targetUnitPrice()).append("\n");
        builder.append("Required Delivery Date: ").append(comparison.requiredDeliveryDate()).append("\n");
        builder.append("Lowest Price Quotation ID: ").append(comparison.lowestPriceQuotationId()).append("\n");
        builder.append("Fastest Delivery Quotation ID: ").append(comparison.fastestDeliveryQuotationId()).append("\n");
        builder.append("Quotations:\n");

        for (QuotationComparisonItemResponse item : comparison.quotations()) {
            builder.append("- quotationId=").append(item.quotationId())
                    .append(", supplier=").append(item.supplierName())
                    .append(" (supplierId=").append(item.supplierId()).append(")")
                    .append(", status=").append(item.status())
                    .append(", offeredUnitPrice=").append(item.offeredUnitPrice())
                    .append(", offeredQuantity=").append(item.offeredQuantity())
                    .append(", estimatedTotalAmount=").append(item.estimatedTotalAmount())
                    .append(", estimatedDeliveryDate=").append(item.estimatedDeliveryDate())
                    .append(", priceDifferenceFromTarget=").append(item.priceDifferenceFromTarget())
                    .append(", meetsRequestedQuantity=").append(item.meetsRequestedQuantity())
                    .append(", meetsRequiredDeliveryDate=").append(item.meetsRequiredDeliveryDate())
                    .append(", lowestPrice=").append(item.lowestPrice())
                    .append(", fastestDelivery=").append(item.fastestDelivery())
                    .append("\n");
        }

        return builder.toString();
    }
}
