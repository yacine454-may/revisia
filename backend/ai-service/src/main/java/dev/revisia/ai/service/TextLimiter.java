package dev.revisia.ai.service;

import dev.revisia.ai.config.AiProperties;
import org.springframework.stereotype.Component;

/** Tronque les textes trop longs avant l'envoi au modèle (coût et taille du contexte). */
// [EXPLICATION] Coupe un texte trop long (30 000 caractères max) avant de l'envoyer à l'IA : limite le coût
// et respecte la taille maximale du modèle.
@Component
public class TextLimiter {

    private final int maxChars;

    public TextLimiter(AiProperties properties) {
        this.maxChars = properties.maxInputChars();
    }

    public String limit(String text) {
        String trimmed = text == null ? "" : text.strip();
        return trimmed.length() <= maxChars ? trimmed : trimmed.substring(0, maxChars);
    }
}
