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
// [EXPLICATION] Une question produite par l'IA : énoncé, 4 choix, index de la bonne réponse (0 à 3),
// explication.
// Spring AI demande au modèle un JSON qui a EXACTEMENT cette forme, puis le convertit en objet Java.
public record GeneratedQuestion(
        String statement,
        List<String> choices,
        int correctIndex,
        String explanation) {
}
