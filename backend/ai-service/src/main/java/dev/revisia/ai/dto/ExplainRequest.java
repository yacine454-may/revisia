package dev.revisia.ai.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Demande d'explication d'une notion ou d'une question.
 *
 * @param question la question de l'étudiant
 * @param context  extrait de cours optionnel servant de référence
 */
// [EXPLICATION] JSON reçu par POST /api/ai/explain : la question à expliquer, un extrait de cours
// (facultatif), la langue.
public record ExplainRequest(
        @NotBlank(message = "la question est obligatoire") String question,
        String context,
        String language) {

    public ExplainRequest {
        if (language == null || language.isBlank()) language = "fr";
    }
}
