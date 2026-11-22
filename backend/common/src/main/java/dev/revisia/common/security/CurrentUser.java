package dev.revisia.common.security;

import dev.revisia.common.error.ApiException;

/**
 * Utilisateur à l'origine de la requête. Construit à partir des en-têtes X-User-* que SEULE la gateway
 * pose, après avoir vérifié le JWT. Il suffit de l'ajouter en paramètre d'une méthode de contrôleur :
 * {@code public QuizDto create(CurrentUser user, ...)}.
 */
public record CurrentUser(long id, String role, String name) {

    public static final String TEACHER = "TEACHER";
    public static final String STUDENT = "STUDENT";

    public boolean isTeacher() {
        return TEACHER.equals(role);
    }

    public boolean isStudent() {
        return STUDENT.equals(role);
    }

    public CurrentUser requireTeacher() {
        if (!isTeacher()) throw ApiException.forbidden("Action réservée aux enseignants.");
        return this;
    }

    public CurrentUser requireStudent() {
        if (!isStudent()) throw ApiException.forbidden("Action réservée aux étudiants.");
        return this;
    }
}
