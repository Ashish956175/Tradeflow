package com.tradeflow.api.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CopilotQuestionRequest(

        @NotBlank(message = "Question is required")
        @Size(max = 1000, message = "Question cannot exceed 1000 characters")
        String question
) {
}
