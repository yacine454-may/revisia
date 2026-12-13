package dev.revisia.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Demande de génération de quiz à partir du texte d'un cours.
 * Les champs optionnels reçoivent une valeur par défaut.
 */
// [EXPLICATION] JSON reçu de quiz-service : le texte du cours, le nombre de questions (5 à 20), la
// difficulté, la langue.
public record QuizGenerationRequest(
        @NotBlank(message = "le texte du cours est obligatoire") String text,
        @Min(5) @Max(20) Integer questionCount,
        Difficulty difficulty,
        String language) {

    public static final int DEFAULT_QUESTION_COUNT = 5;

    public QuizGenerationRequest {
        if (questionCount == null) questionCount = DEFAULT_QUESTION_COUNT;
        if (difficulty == null) difficulty = Difficulty.MEDIUM;
        if (language == null || language.isBlank()) language = "fr";
    }
}
