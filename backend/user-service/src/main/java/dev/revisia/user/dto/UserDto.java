package dev.revisia.user.dto;

import dev.revisia.user.domain.AppUser;

/** Vue publique d'un utilisateur (jamais le hash du mot de passe). */
public record UserDto(Long id, String email, String name, String role, String avatarUrl) {

    public static UserDto from(AppUser u) {
        String avatar = u.getAvatarFile() == null ? null : "/api/media/avatars/" + u.getAvatarFile();
        return new UserDto(u.getId(), u.getEmail(), u.getName(), u.getRole().name(), avatar);
    }
}
