package com.tradeflow.api.quotation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record QuotationComparisonResponse(
        Long procurementRequestId,
        Long productId,
        String productName,
        Integer requestedQuantity,
        BigDecimal targetUnitPrice,
        LocalDate requiredDeliveryDate,
        int totalQuotations,
        Long lowestPriceQuotationId,
        Long fastestDeliveryQuotationId,
        List<QuotationComparisonItemResponse> quotations
) {
}
