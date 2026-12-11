package com.tradeflow.api.ai;

import com.tradeflow.api.inventory.OrganizationInventoryService;
import com.tradeflow.api.inventory.OrganizationInventorySummaryResponse;
import com.tradeflow.api.organization.OrganizationCapability;
import com.tradeflow.api.procurement.ProcurementRequestService;
import com.tradeflow.api.quotation.QuotationComparisonItemResponse;
import com.tradeflow.api.quotation.QuotationComparisonResponse;
import com.tradeflow.api.quotation.QuotationService;
import com.tradeflow.api.quotation.QuotationStatus;
import com.tradeflow.api.security.MembershipAuthorizationService;
import com.tradeflow.api.order.PurchaseOrderService;
import com.tradeflow.api.user.User;
import com.tradeflow.api.user.UserRole;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TradeFlowAiServiceTest {

    private static final String BUYER_EMAIL = "buyer@tradeflow.test";
    private static final String ADMIN_EMAIL = "admin@tradeflow.test";
    private static final Long ORG_ID = 10L;
    private static final Long RFQ_ID = 50L;

    @Mock
    private QuotationService quotationService;

    @Mock
    private MembershipAuthorizationService authorizationService;

    @Mock
    private OrganizationInventoryService organizationInventoryService;

    @Mock
    private PurchaseOrderService purchaseOrderService;

    @Mock
    private ProcurementRequestService procurementRequestService;

    @Mock
    private ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;

    private TradeFlowAiTools aiTools;
    private User buyer;
    private User admin;

    @BeforeEach
    void setUp() {
        aiTools = new TradeFlowAiTools(
                organizationInventoryService,
                purchaseOrderService,
                procurementRequestService,
                quotationService
        );
        buyer = mock(User.class);
        admin = mock(User.class);
        lenient().when(buyer.getRole()).thenReturn(UserRole.BUYER);
        lenient().when(admin.getRole()).thenReturn(UserRole.ADMIN);
    }

    private TradeFlowAiService createEnabledService() {
        lenient().when(chatClientBuilderProvider.getIfAvailable())
                .thenReturn(chatClientBuilder);
        lenient().when(chatClientBuilder.build()).thenReturn(chatClient);
        lenient().when(chatClient.prompt()).thenReturn(requestSpec);
        lenient().when(requestSpec.system(anyString())).thenReturn(requestSpec);
        lenient().when(requestSpec.user(anyString())).thenReturn(requestSpec);
        lenient().when(requestSpec.tools(any(Object[].class))).thenReturn(requestSpec);
        lenient().when(requestSpec.toolContext(anyMap())).thenReturn(requestSpec);
        lenient().when(requestSpec.call()).thenReturn(callResponseSpec);

        return new TradeFlowAiService(
                quotationService,
                authorizationService,
                aiTools,
                chatClientBuilderProvider,
                "openai",
                "test-api-key"
        );
    }

    private QuotationComparisonResponse sampleComparison(boolean empty) {
        List<QuotationComparisonItemResponse> items = empty
                ? List.of()
                : List.of(new QuotationComparisonItemResponse(
                        101L, 5L, "Supplier A", QuotationStatus.SUBMITTED,
                        new BigDecimal("95.00"), 100, new BigDecimal("9500.00"),
                        LocalDate.now().plusDays(10), new BigDecimal("-5.00"),
                        true, true, true, true
                ));

        return new QuotationComparisonResponse(
                RFQ_ID, 1L, "Safety Gloves", 100, new BigDecimal("100.00"),
                LocalDate.now().plusDays(14), items.size(),
                empty ? null : 101L, empty ? null : 101L, items
        );
    }

    @Test
    void analyzeQuotations_whenAiDisabled_shouldReturnServiceUnavailable() {
        when(quotationService.compareQuotations(RFQ_ID, BUYER_EMAIL))
                .thenReturn(sampleComparison(false));

        TradeFlowAiService disabledService = new TradeFlowAiService(
                quotationService,
                authorizationService,
                aiTools,
                chatClientBuilderProvider,
                "none",
                ""
        );

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> disabledService.analyzeQuotations(RFQ_ID, BUYER_EMAIL)
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void analyzeQuotations_withNoQuotations_shouldReturnConflict() {
        when(quotationService.compareQuotations(RFQ_ID, BUYER_EMAIL))
                .thenReturn(sampleComparison(true));

        TradeFlowAiService service = createEnabledService();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.analyzeQuotations(RFQ_ID, BUYER_EMAIL)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void analyzeQuotations_shouldReturnVerifiedFactsAndSanitizeHallucinatedId() {
        QuotationComparisonResponse comparison = sampleComparison(false);
        when(quotationService.compareQuotations(RFQ_ID, BUYER_EMAIL))
                .thenReturn(comparison);

        TradeFlowAiService service = createEnabledService();

        when(callResponseSpec.entity(QuotationAnalysisAiDraft.class))
                .thenReturn(new QuotationAnalysisAiDraft(
                        "Supplier A meets price and delivery targets.",
                        9999L, // Hallucinated quotation ID not in comparison
                        "Best overall offer.",
                        List.of("Lowest price and fastest delivery"),
                        List.of()
                ));

        QuotationAnalysisResponse response =
                service.analyzeQuotations(RFQ_ID, BUYER_EMAIL);

        assertTrue(response.aiGenerated());
        assertSame(comparison, response.verifiedComparison());
        assertEquals(
                "Supplier A meets price and delivery targets.",
                response.aiInsights().executiveSummary()
        );
        // Hallucinated quotation ID must be sanitized to null.
        assertNull(response.aiInsights().recommendedQuotationId());
    }

    @Test
    void analyzeQuotations_whenModelThrows_shouldReturnServiceUnavailable() {
        when(quotationService.compareQuotations(RFQ_ID, BUYER_EMAIL))
                .thenReturn(sampleComparison(false));

        TradeFlowAiService service = createEnabledService();
        when(callResponseSpec.entity(QuotationAnalysisAiDraft.class))
                .thenThrow(new RuntimeException("Upstream timeout"));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.analyzeQuotations(RFQ_ID, BUYER_EMAIL)
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void askCopilot_asPlatformAdmin_shouldBeForbidden() {
        when(authorizationService.getAuthenticatedUser(ADMIN_EMAIL))
                .thenReturn(admin);

        TradeFlowAiService service = createEnabledService();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.askCopilot(
                        ORG_ID,
                        new CopilotQuestionRequest("What is low in stock?"),
                        ADMIN_EMAIL
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void askCopilot_shouldAuthorizeAndPassToolContext() {
        when(authorizationService.getAuthenticatedUser(BUYER_EMAIL))
                .thenReturn(buyer);

        TradeFlowAiService service = createEnabledService();
        when(callResponseSpec.content())
                .thenReturn("You have 2 low-stock products.");

        CopilotAnswerResponse response = service.askCopilot(
                ORG_ID,
                new CopilotQuestionRequest("What is low in stock?"),
                BUYER_EMAIL
        );

        assertEquals(ORG_ID, response.organizationId());
        assertEquals("You have 2 low-stock products.", response.answer());
        assertTrue(response.aiGenerated());

        verify(authorizationService).requireAnyOrganizationCapability(
                BUYER_EMAIL,
                ORG_ID,
                OrganizationCapability.BUYER,
                OrganizationCapability.SUPPLIER
        );
        verify(requestSpec).toolContext(Map.of(
                TradeFlowAiTools.CONTEXT_EMAIL, BUYER_EMAIL,
                TradeFlowAiTools.CONTEXT_ORG_ID, ORG_ID
        ));
    }

    @Test
    void aiTools_getInventorySummary_shouldDelegateUsingToolContext() {
        OrganizationInventorySummaryResponse summary =
                new OrganizationInventorySummaryResponse(
                        4L, 200L, 20L, 180L, 1L, 0L, 3L, new BigDecimal("5000.0000")
                );

        when(organizationInventoryService.getInventorySummary(ORG_ID, BUYER_EMAIL))
                .thenReturn(summary);

        ToolContext context = new ToolContext(Map.of(
                TradeFlowAiTools.CONTEXT_EMAIL, BUYER_EMAIL,
                TradeFlowAiTools.CONTEXT_ORG_ID, ORG_ID
        ));

        OrganizationInventorySummaryResponse result =
                aiTools.getInventorySummary(context);

        assertSame(summary, result);
    }
}
