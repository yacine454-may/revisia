package dev.revisia.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Utilisateur de RévisIA. Table "users" ("user" est un mot réservé en PostgreSQL). */
// [EXPLICATION] ENTITÉ = une TABLE de la base. Chaque objet AppUser = une LIGNE de la table « users » (base
// userdb).
// Hibernate (JPA) crée la table tout seul à partir de cette classe.
@Entity
@Table(name = "users")
public class AppUser {

    // [EXPLICATION] Clé primaire : l'id est donné automatiquement par la base (1, 2, 3...).
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 160)
    // [EXPLICATION] E-mail unique : deux comptes ne peuvent pas avoir le même.
    private String email;

    /** Hash BCrypt, jamais le mot de passe en clair. */
    @Column(nullable = false)
    // [EXPLICATION] Le mot de passe n'est JAMAIS stocké en clair : seulement son « hash » BCrypt (illisible
    // et irréversible).
    private String passwordHash;

    @Column(nullable = false, length = 120)
    private String name;

    /** Stocké en texte (VARCHAR) : on peut ajouter un rôle sans modifier la colonne. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    // [EXPLICATION] Rôle : STUDENT, TEACHER ou ADMIN (voir Role.java).
    private Role role;

    /** false = compte enseignant en attente de validation par l'administrateur (connexion refusée). */
    @Column(nullable = false, columnDefinition = "boolean default true")
    // [EXPLICATION] Un compte enseignant est créé avec approved = false : il doit attendre la validation de
    // l'admin.
    private boolean approved = true;

    /** Nom du fichier d'avatar dans le stockage (null = pas d'avatar). */
    private String avatarFile;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    // [EXPLICATION] Constructeur vide obligatoire pour Hibernate (il s'en sert pour relire les lignes de la
    // base).
    protected AppUser() {
    }

    public AppUser(String email, String passwordHash, String name, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
        this.role = role;
    }

    // [EXPLICATION] Getters / setters : lire et modifier les champs de l'objet.
    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getName() { return name; }
    public Role getRole() { return role; }
    public boolean isApproved() { return approved; }
    public String getAvatarFile() { return avatarFile; }
    public Instant getCreatedAt() { return createdAt; }

    public void setAvatarFile(String avatarFile) { this.avatarFile = avatarFile; }
    public void setName(String name) { this.name = name; }
    public void setEmail(String email) { this.email = email; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setRole(Role role) { this.role = role; }
    public void setApproved(boolean approved) { this.approved = approved; }
}
