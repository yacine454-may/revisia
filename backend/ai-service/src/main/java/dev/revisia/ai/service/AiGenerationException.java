package dev.revisia.ai.service;

/** La réponse du modèle est inexploitable (JSON invalide, quiz vide...). */
public class AiGenerationException extends RuntimeException {

    public AiGenerationException(String message) {
        super(message);
    }

    public AiGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
