package dev.revisia.common.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.stream.Collectors;

/**
 * Erreurs au format RFC 7807 (ProblemDetail), sans stacktrace.
 * ResponseEntityExceptionHandler gère déjà les erreurs standard de Spring MVC (JSON illisible, 404,
 * méthode non autorisée, fichier trop gros...). On ajoute nos erreurs métier et un filet de sécurité.
 */
// [EXPLICATION] GESTION DES ERREURS commune à tous les services : toute exception remonte ici
// et devient une réponse JSON propre (ProblemDetail : status, title, detail), sans pile d'erreur Java.
// C'est le message « detail » que le frontend affiche à l'utilisateur.
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class CommonExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(CommonExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    // [EXPLICATION] Nos erreurs métier : on garde leur code HTTP et leur message.
    ProblemDetail onApi(ApiException e) {
        return problem(e.status(), e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    // [EXPLICATION] Toute autre erreur (bug, base indisponible...) : 500 + message générique ; le détail va
    // dans les logs.
    ProblemDetail onUnexpected(Exception e) {
        log.error("Erreur inattendue", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne. Réessayez plus tard.");
    }

    /** Message lisible : "champ : raison, champ : raison". */
    @Override
    // [EXPLICATION] Erreurs de validation (@NotBlank, @Size... sur les DTO) : on liste les champs fautifs.
    protected ResponseEntity<Object> handleMethodArgumentNotValid(@NonNull MethodArgumentNotValidException e,
                                                                  @NonNull HttpHeaders headers,
                                                                  @NonNull HttpStatusCode status,
                                                                  @NonNull WebRequest request) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest().body(problem(HttpStatus.BAD_REQUEST, detail));
    }

    public static ProblemDetail problem(HttpStatus status, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(status.getReasonPhrase());
        return pd;
    }
}
