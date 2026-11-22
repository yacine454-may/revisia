package dev.revisia.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Objets échangés avec le frontend pour l'authentification. */
public final class AuthDtos {

    private AuthDtos() {
    }

    /** Inscription : crée toujours un compte ÉTUDIANT (les enseignants viennent des données de test). */
    public record RegisterRequest(
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(min = 8, max = 72, message = "8 caractères minimum") String password,
            @NotBlank @Size(max = 120) String name) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record AuthResponse(String token, long expiresInSeconds, UserDto user) {
    }
}
