package dev.revisia.user.dto;

import dev.revisia.user.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Objets échangés avec le frontend : authentification, profil, administration. */
// [EXPLICATION] DTO (Data Transfer Object) = la forme du JSON échangé avec le frontend.
// Chaque « record » ci-dessous = un JSON reçu ou renvoyé. Les annotations (@NotBlank, @Email, @Size)
// VALIDENT les données reçues : si un champ est faux, réponse 400 avec le nom du champ.
public final class AuthDtos {

    private AuthDtos() {
    }

    /** Inscription : l'utilisateur choisit étudiant ou enseignant (un enseignant attend la validation de l'admin). */
    // [EXPLICATION] JSON reçu par POST /api/auth/register (page Inscription).
    public record RegisterRequest(
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(min = 8, max = 72, message = "8 caractères minimum") String password,
            @NotBlank @Size(max = 120) String name,
            @NotNull(message = "choisissez Étudiant ou Enseignant") Role role) {
    }

    // [EXPLICATION] JSON reçu par POST /api/auth/login : { email, password }.
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    /** token = null quand le compte attend la validation de l'administrateur (enseignant). */
    // [EXPLICATION] JSON renvoyé après la connexion : le JWT (token), sa durée et l'utilisateur. Le frontend
    // le range dans le localStorage.
    public record AuthResponse(String token, long expiresInSeconds, UserDto user) {
    }

    /** Modification du profil (page « Mon profil »). */
    public record UpdateProfileRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 160) String email) {
    }

    /** Changement de mot de passe : l'ancien est demandé pour confirmer que c'est bien l'utilisateur. */
    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "8 caractères minimum") String newPassword) {
    }

    /** Suppression de son propre compte : le mot de passe est redemandé. */
    public record DeleteAccountRequest(@NotBlank String password) {
    }

    /** Administration : nouveau mot de passe d'un utilisateur (« mot de passe oublié »). */
    public record ResetPasswordRequest(
            @NotBlank @Size(min = 8, max = 72, message = "8 caractères minimum") String newPassword) {
    }

    /** Administration : changement de rôle. */
    public record ChangeRoleRequest(@NotNull Role role) {
    }
}
