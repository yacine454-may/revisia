package dev.revisia.user.dto;

import dev.revisia.user.domain.AppUser;

import java.time.Instant;

/** Vue publique d'un utilisateur (jamais le hash du mot de passe). */
// [EXPLICATION] Ce que le frontend reçoit pour un utilisateur. Le hash du mot de passe n'y est jamais.
public record UserDto(Long id, String email, String name, String role, boolean approved, String avatarUrl, Instant createdAt) {

    // [EXPLICATION] Transforme l'entité (ligne de la base) en DTO (JSON) ; l'avatar devient une URL
    // /api/media/avatars/...
    public static UserDto from(AppUser u) {
        String avatar = u.getAvatarFile() == null ? null : "/api/media/avatars/" + u.getAvatarFile();
        return new UserDto(u.getId(), u.getEmail(), u.getName(), u.getRole().name(), u.isApproved(), avatar, u.getCreatedAt());
    }
}
