package dev.revisia.ai.dto;

import java.util.List;

/**
 * Question à choix multiple générée par l'IA.
 *
 * @param statement    énoncé
 * @param choices      exactement 4 propositions
 * @param correctIndex index (0 à 3) de la bonne réponse dans {@code choices}
 * @param explanation  justification de la bonne réponse
 */
public record GeneratedQuestion(
        String statement,
        List<String> choices,
        int correctIndex,
        String explanation) {
}
