package dev.revisia.user.domain;

// [EXPLICATION] ENUM = liste fixe de valeurs possibles. Les 3 rôles de l'application.
public enum Role {
    TEACHER,
    STUDENT,
    /** Administrateur : valide les comptes enseignants et gère les comptes. */
    ADMIN
}
