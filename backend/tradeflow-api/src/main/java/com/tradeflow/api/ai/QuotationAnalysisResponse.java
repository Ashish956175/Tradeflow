package com.tradeflow.api.ai;

import com.tradeflow.api.quotation.QuotationComparisonResponse;

public record QuotationAnalysisResponse(
        boolean aiGenerated,
        String disclaimer,
        QuotationComparisonResponse verifiedComparison,
        QuotationAnalysisAiDraft aiInsights
) {
}
