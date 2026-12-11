package com.tradeflow.api.ai;

import com.tradeflow.api.inventory.OrganizationInventoryService;
import com.tradeflow.api.inventory.OrganizationInventorySummaryResponse;
import com.tradeflow.api.inventory.OrganizationLowStockProductResponse;
import com.tradeflow.api.order.OrderStatus;
import com.tradeflow.api.order.PurchaseOrder;
import com.tradeflow.api.order.PurchaseOrderService;
import com.tradeflow.api.procurement.ProcurementRequest;
import com.tradeflow.api.procurement.ProcurementRequestService;
import com.tradeflow.api.procurement.ProcurementStatus;
import com.tradeflow.api.quotation.QuotationComparisonResponse;
import com.tradeflow.api.quotation.QuotationService;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Component
public class TradeFlowAiTools {

    public static final String CONTEXT_EMAIL = "authenticatedEmail";
    public static final String CONTEXT_ORG_ID = "organizationId";

    private final OrganizationInventoryService organizationInventoryService;
    private final PurchaseOrderService purchaseOrderService;
    private final ProcurementRequestService procurementRequestService;
    private final QuotationService quotationService;

    public TradeFlowAiTools(
            OrganizationInventoryService organizationInventoryService,
            PurchaseOrderService purchaseOrderService,
            ProcurementRequestService procurementRequestService,
            QuotationService quotationService
    ) {
        this.organizationInventoryService = organizationInventoryService;
        this.purchaseOrderService = purchaseOrderService;
        this.procurementRequestService = procurementRequestService;
        this.quotationService = quotationService;
    }

    public record OrderSummary(
            Long orderId,
            String orderNumber,
            OrderStatus status,
            Integer orderedQuantity,
            BigDecimal agreedUnitPrice,
            BigDecimal totalAmount,
            LocalDate expectedDeliveryDate,
            String productName,
            String supplierName
    ) {
    }

    public record ProcurementRequestSummary(
            Long id,
            String productName,
            Integer requestedQuantity,
            BigDecimal targetUnitPrice,
            LocalDate requiredDeliveryDate,
            ProcurementStatus status
    ) {
    }

    @Tool(description = "Get aggregated inventory summary metrics (total products, on-hand units, reserved units, available units, low-stock counts, total value) for the active organization.")
    public OrganizationInventorySummaryResponse getInventorySummary(
            ToolContext toolContext
    ) {
        String email = requireEmail(toolContext);
        Long organizationId = requireOrganizationId(toolContext);
        return organizationInventoryService.getInventorySummary(
                organizationId,
                email
        );
    }

    @Tool(description = "Get low-stock and out-of-stock products for the active organization.")
    public List<OrganizationLowStockProductResponse> getLowStockProducts(
            @ToolParam(required = false, description = "Optional filter: LOW_STOCK or OUT_OF_STOCK")
            String status,
            ToolContext toolContext
    ) {
        String email = requireEmail(toolContext);
        Long organizationId = requireOrganizationId(toolContext);
        return organizationInventoryService.getLowStockProducts(
                organizationId,
                0,
                20,
                "onHandQuantity",
                "asc",
                status,
                email
        ).getContent();
    }

    @Tool(description = "Get recent purchase orders for the active organization, optionally filtered by status (CREATED, CONFIRMED, SHIPPED, DELIVERED, CANCELLED).")
    public List<OrderSummary> getOrganizationOrders(
            @ToolParam(required = false, description = "Optional order status: CREATED, CONFIRMED, SHIPPED, DELIVERED, or CANCELLED")
            String status,
            ToolContext toolContext
    ) {
        String email = requireEmail(toolContext);
        Long organizationId = requireOrganizationId(toolContext);

        OrderStatus parsedStatus = null;
        if (status != null && !status.isBlank()) {
            parsedStatus = OrderStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        }

        List<PurchaseOrder> orders = purchaseOrderService.getOrganizationOrders(
                organizationId,
                parsedStatus,
                email
        );

        return orders.stream()
                .limit(20)
                .map(po -> new OrderSummary(
                        po.getId(),
                        po.getOrderNumber(),
                        po.getStatus(),
                        po.getOrderedQuantity(),
                        po.getAgreedUnitPrice(),
                        po.getTotalAmount(),
                        po.getExpectedDeliveryDate(),
                        po.getQuotation().getProcurementRequest().getProduct().getName(),
                        po.getQuotation().getSupplier().getName()
                ))
                .toList();
    }

    @Tool(description = "Get procurement requests (RFQs) created by the active buyer organization.")
    public List<ProcurementRequestSummary> getBuyerProcurementRequests(
            ToolContext toolContext
    ) {
        String email = requireEmail(toolContext);
        Long organizationId = requireOrganizationId(toolContext);

        List<ProcurementRequest> requests =
                procurementRequestService.getMyProcurementRequests(
                        email,
                        organizationId
                );

        return requests.stream()
                .limit(20)
                .map(req -> new ProcurementRequestSummary(
                        req.getId(),
                        req.getProduct().getName(),
                        req.getRequestedQuantity(),
                        req.getTargetUnitPrice(),
                        req.getRequiredDeliveryDate(),
                        req.getStatus()
                ))
                .toList();
    }

    @Tool(description = "Compare all supplier quotations submitted for a specific procurement request ID owned by the buyer organization.")
    public QuotationComparisonResponse compareQuotationsForRequest(
            @ToolParam(description = "The procurement request ID to compare quotations for")
            Long procurementRequestId,
            ToolContext toolContext
    ) {
        String email = requireEmail(toolContext);
        return quotationService.compareQuotations(procurementRequestId, email);
    }

    private String requireEmail(ToolContext toolContext) {
        Object email = toolContext.getContext().get(CONTEXT_EMAIL);
        if (email == null) {
            throw new IllegalStateException("Authenticated email missing from tool context");
        }
        return email.toString();
    }

    private Long requireOrganizationId(ToolContext toolContext) {
        Object organizationId = toolContext.getContext().get(CONTEXT_ORG_ID);
        if (organizationId instanceof Long id) {
            return id;
        }
        throw new IllegalStateException("Organization ID missing from tool context");
    }
}
