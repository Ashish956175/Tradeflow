package com.tradeflow.api.quotation;

import java.math.BigDecimal;
import java.time.LocalDate;

public record QuotationComparisonItemResponse(
        Long quotationId,
        Long supplierId,
        String supplierName,
        QuotationStatus status,
        BigDecimal offeredUnitPrice,
        Integer offeredQuantity,
        BigDecimal estimatedTotalAmount,
        LocalDate estimatedDeliveryDate,
        BigDecimal priceDifferenceFromTarget,
        boolean meetsRequestedQuantity,
        boolean meetsRequiredDeliveryDate,
        boolean lowestPrice,
        boolean fastestDelivery
) {
}
