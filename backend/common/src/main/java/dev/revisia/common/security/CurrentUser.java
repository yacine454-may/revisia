package dev.revisia.common.security;

import dev.revisia.common.error.ApiException;

/**
 * Utilisateur à l'origine de la requête, lu dans le JWT vérifié par le service lui-même
 * (voir {@link ServiceSecurityFilter}). Il suffit de l'ajouter en paramètre d'une méthode de contrôleur :
 * {@code public QuizDto create(CurrentUser user, ...)}.
 */
// [EXPLICATION] L'UTILISATEUR CONNECTÉ (id, rôle, nom), lu dans le JWT. « record » = petite classe de données
// non modifiable.
// Les contrôleurs le reçoivent en paramètre et vérifient le rôle avec requireTeacher(), requireStudent() ou
// requireAdmin().
public record CurrentUser(long id, String role, String name) {

    public static final String TEACHER = "TEACHER";
    public static final String STUDENT = "STUDENT";
    public static final String ADMIN = "ADMIN";

    public boolean isTeacher() {
        return TEACHER.equals(role);
    }

    public boolean isStudent() {
        return STUDENT.equals(role);
    }

    public boolean isAdmin() {
        return ADMIN.equals(role);
    }

    // [EXPLICATION] Lance une erreur 403 si l'utilisateur n'est pas enseignant (contrôle des RÔLES côté
    // backend).
    public CurrentUser requireTeacher() {
        if (!isTeacher()) throw ApiException.forbidden("Action réservée aux enseignants.");
        return this;
    }

    public CurrentUser requireStudent() {
        if (!isStudent()) throw ApiException.forbidden("Action réservée aux étudiants.");
        return this;
    }

    public CurrentUser requireAdmin() {
        if (!isAdmin()) throw ApiException.forbidden("Action réservée à l'administrateur.");
        return this;
    }
}
