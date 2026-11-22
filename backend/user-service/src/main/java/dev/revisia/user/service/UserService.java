package dev.revisia.user.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.user.domain.AppUser;
import dev.revisia.user.domain.Role;
import dev.revisia.user.dto.AuthDtos.AuthResponse;
import dev.revisia.user.dto.AuthDtos.LoginRequest;
import dev.revisia.user.dto.AuthDtos.RegisterRequest;
import dev.revisia.user.dto.UserDto;
import dev.revisia.user.repository.UserRepository;
import dev.revisia.user.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserService {

    public static final String AVATAR_FOLDER = "avatars";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final FileStorage storage;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                       FileStorage storage) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.storage = storage;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw ApiException.conflict("Un compte existe déjà avec cet e-mail.");
        }
        AppUser user = users.save(new AppUser(request.email().strip().toLowerCase(),
                passwordEncoder.encode(request.password()), request.name().strip(), Role.STUDENT));
        return authResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        AppUser user = users.findByEmailIgnoreCase(request.email().strip())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                // Même message dans les deux cas : on ne révèle pas si l'e-mail existe.
                .orElseThrow(() -> ApiException.unauthorized("E-mail ou mot de passe incorrect."));
        return authResponse(user);
    }

    @Transactional(readOnly = true)
    public UserDto get(long id) {
        return UserDto.from(find(id));
    }

    @Transactional
    public UserDto updateAvatar(long id, MultipartFile file) {
        AppUser user = find(id);
        user.setAvatarFile(storage.save(AVATAR_FOLDER, file, FileStorage.IMAGE_TYPES));
        return UserDto.from(user);
    }

    private AppUser find(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));
    }

    private AuthResponse authResponse(AppUser user) {
        return new AuthResponse(jwtService.createToken(user), jwtService.validitySeconds(), UserDto.from(user));
    }
}
