package dev.revisia.ai.service;

/** La réponse du modèle est inexploitable (JSON invalide, quiz vide...). */
// [EXPLICATION] Erreur quand la réponse de l'IA est inutilisable (JSON invalide, aucune question valide).
// Devient une erreur 502.
public class AiGenerationException extends RuntimeException {

    public AiGenerationException(String message) {
        super(message);
    }

    public AiGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
