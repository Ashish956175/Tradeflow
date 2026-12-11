package com.tradeflow.api.ai;

import java.util.List;

public record QuotationAnalysisAiDraft(
        String executiveSummary,
        Long recommendedQuotationId,
        String recommendationRationale,
        List<String> priceVsDeliveryTradeOffs,
        List<String> missingInformationAndRisks
) {
}
