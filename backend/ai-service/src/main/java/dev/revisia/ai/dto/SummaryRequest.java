package dev.revisia.ai.dto;

import jakarta.validation.constraints.NotBlank;

public record SummaryRequest(
        @NotBlank(message = "le texte à résumer est obligatoire") String text,
        String language) {

    public SummaryRequest {
        if (language == null || language.isBlank()) language = "fr";
    }
}
