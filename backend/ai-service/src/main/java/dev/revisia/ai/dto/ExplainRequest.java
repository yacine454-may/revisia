package dev.revisia.ai.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Demande d'explication d'une notion ou d'une question.
 *
 * @param question la question de l'étudiant
 * @param context  extrait de cours optionnel servant de référence
 */
public record ExplainRequest(
        @NotBlank(message = "la question est obligatoire") String question,
        String context,
        String language) {

    public ExplainRequest {
        if (language == null || language.isBlank()) language = "fr";
    }
}
