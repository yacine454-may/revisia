package dev.revisia.ai.service;

import dev.revisia.ai.config.AiProperties;
import org.springframework.stereotype.Component;

/** Tronque les textes trop longs avant l'envoi au modèle (coût et taille du contexte). */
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
