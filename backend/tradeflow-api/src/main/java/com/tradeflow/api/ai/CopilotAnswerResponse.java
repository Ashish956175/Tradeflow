package com.tradeflow.api.ai;

public record CopilotAnswerResponse(
        Long organizationId,
        String question,
        String answer,
        boolean aiGenerated,
        String disclaimer
) {
}
