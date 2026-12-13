package dev.revisia.ai.web;

import dev.revisia.ai.service.AiGenerationException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

import java.util.stream.Collectors;

/** Réponses d'erreur au format RFC 7807 (ProblemDetail), sans stacktrace. */
// [EXPLICATION] GESTION DES ERREURS propre à ai-service (passe avant celle du module common).
// Problème avec le fournisseur d'IA (clé, quota, panne) → 502 « Service IA indisponible ».
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE) // passe avant le gestionnaire générique du module common (erreurs IA → 502)
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail onInvalidBody(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return problem(HttpStatus.BAD_REQUEST, "Requête invalide", detail);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail onInvalidParam(ConstraintViolationException e) {
        return problem(HttpStatus.BAD_REQUEST, "Requête invalide", e.getMessage());
    }

    @ExceptionHandler(AiGenerationException.class)
    ProblemDetail onBadGeneration(AiGenerationException e) {
        log.warn("Génération IA inexploitable : {}", e.getMessage(), e.getCause());
        return problem(HttpStatus.BAD_GATEWAY, "Réponse de l'IA inexploitable", e.getMessage() + " Réessayez.");
    }

    @ExceptionHandler({NonTransientAiException.class, TransientAiException.class, RestClientException.class})
    ProblemDetail onProviderError(RuntimeException e) {
        log.error("Erreur lors de l'appel à OpenAI : {}", e.getMessage());
        return problem(HttpStatus.BAD_GATEWAY, "Service IA indisponible",
                "L'appel à OpenAI a échoué (clé API, quota ou indisponibilité). Réessayez plus tard.");
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        return pd;
    }
}
