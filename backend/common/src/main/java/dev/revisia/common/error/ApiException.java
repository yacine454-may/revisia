package dev.revisia.common.error;

import org.springframework.http.HttpStatus;

/** Erreur métier traduite en réponse HTTP (ProblemDetail) par {@link CommonExceptionHandler}. */
// [EXPLICATION] Erreur « métier » qu'on lance dans le code (ex. throw ApiException.notFound("Quiz
// introuvable")).
// CommonExceptionHandler la transforme en réponse HTTP avec le bon code (400, 401, 403, 404, 409).
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    // [EXPLICATION] Raccourcis : 400 = requête invalide, 401 = pas connecté, 403 = interdit, 404 =
    // introuvable, 409 = conflit.
    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    public static ApiException unauthorized(String message) {
        return new ApiException(HttpStatus.UNAUTHORIZED, message);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}
