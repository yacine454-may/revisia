package dev.revisia.user.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.user.domain.AppUser;
import dev.revisia.user.domain.Role;
import dev.revisia.user.dto.AuthDtos.AuthResponse;
import dev.revisia.user.dto.AuthDtos.ChangePasswordRequest;
import dev.revisia.user.dto.AuthDtos.LoginRequest;
import dev.revisia.user.dto.AuthDtos.RegisterRequest;
import dev.revisia.user.dto.AuthDtos.UpdateProfileRequest;
import dev.revisia.user.dto.UserDto;
import dev.revisia.user.repository.UserRepository;
import dev.revisia.user.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

// [EXPLICATION] SERVICE = la LOGIQUE MÉTIER de user-service. Les contrôleurs (web/) appellent ces méthodes.
// @Transactional : tout ce que fait la méthode dans la base est validé ensemble, ou annulé en cas d'erreur.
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

    // ===================== Inscription, connexion =====================

    /**
     * Étudiant : compte actif tout de suite (JWT renvoyé).
     * Enseignant : compte créé « en attente » ; seul l'administrateur peut le valider (pas de JWT).
     */
    @Transactional
    // [EXPLICATION] INSCRIPTION : vérifie que l'e-mail est libre, hache le mot de passe, enregistre.
    // Étudiant : JWT renvoyé tout de suite. Enseignant : pas de JWT, il attend l'admin.
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) throw ApiException.badRequest("Choisissez Étudiant ou Enseignant.");
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw ApiException.conflict("Un compte existe déjà avec cet e-mail.");
        }
        AppUser user = new AppUser(request.email().strip().toLowerCase(),
                passwordEncoder.encode(request.password()), request.name().strip(), request.role());
        user.setApproved(request.role() == Role.STUDENT);
        users.save(user);
        return user.isApproved() ? authResponse(user) : new AuthResponse(null, 0, UserDto.from(user));
    }

    @Transactional(readOnly = true)
    // [EXPLICATION] CONNEXION : cherche l'e-mail, compare le mot de passe avec le hash BCrypt,
    // refuse un enseignant non validé, puis crée le JWT (authResponse).
    public AuthResponse login(LoginRequest request) {
        AppUser user = users.findByEmailIgnoreCase(request.email().strip())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                // Même message dans les deux cas : on ne révèle pas si l'e-mail existe.
                .orElseThrow(() -> ApiException.unauthorized("E-mail ou mot de passe incorrect."));
        if (!user.isApproved()) {
            throw ApiException.forbidden("Votre compte enseignant attend la validation de l'administrateur.");
        }
        return authResponse(user);
    }

    // ===================== Profil (l'utilisateur connecté) =====================

    @Transactional(readOnly = true)
    public UserDto get(long id) {
        return UserDto.from(find(id));
    }

    /** Nom et e-mail. Renvoie un nouveau JWT, car le nom y figure. */
    @Transactional
    // [EXPLICATION] Changement de nom / e-mail : nouveau JWT renvoyé car le nom est écrit dans le jeton.
    public AuthResponse updateProfile(long id, UpdateProfileRequest request) {
        AppUser user = find(id);
        String email = request.email().strip().toLowerCase();
        if (!email.equals(user.getEmail()) && users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Un compte existe déjà avec cet e-mail.");
        }
        user.setEmail(email);
        user.setName(request.name().strip());
        return authResponse(user);
    }

    @Transactional
    public void changePassword(long id, ChangePasswordRequest request) {
        AppUser user = find(id);
        checkPassword(user, request.currentPassword());
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    }

    @Transactional
    public UserDto updateAvatar(long id, MultipartFile file) {
        AppUser user = find(id);
        user.setAvatarFile(storage.save(AVATAR_FOLDER, file, FileStorage.IMAGE_TYPES));
        return UserDto.from(user);
    }

    /** Suppression de son propre compte (mot de passe redemandé). L'administrateur ne peut pas se supprimer. */
    @Transactional
    public void deleteOwnAccount(long id, String password) {
        AppUser user = find(id);
        if (user.getRole() == Role.ADMIN) throw ApiException.forbidden("Le compte administrateur ne peut pas être supprimé.");
        checkPassword(user, password);
        remove(user);
    }

    /** Noms et avatars de plusieurs utilisateurs (bulletins de l'enseignant, administration). */
    @Transactional(readOnly = true)
    // [EXPLICATION] Noms de plusieurs utilisateurs (utilisé par la page Bulletins de l'enseignant).
    public List<UserDto> byIds(CurrentUser requester, List<Long> ids) {
        if (!requester.isTeacher() && !requester.isAdmin()) {
            throw ApiException.forbidden("Action réservée aux enseignants.");
        }
        return users.findAllById(ids).stream().map(UserDto::from).toList();
    }

    // ===================== Administration =====================

    @Transactional(readOnly = true)
    public List<UserDto> all(CurrentUser admin) {
        admin.requireAdmin();
        return users.findAllByOrderByApprovedAscCreatedAtDesc().stream().map(UserDto::from).toList();
    }

    /** L'administrateur valide un compte enseignant : il peut maintenant se connecter. */
    @Transactional
    // [EXPLICATION] L'ADMIN valide un compte enseignant : il pourra se connecter.
    public UserDto approve(CurrentUser admin, long id) {
        admin.requireAdmin();
        AppUser user = find(id);
        user.setApproved(true);
        return UserDto.from(user);
    }

    @Transactional
    public UserDto changeRole(CurrentUser admin, long id, Role role) {
        AppUser user = notSelf(admin, id);
        user.setRole(role);
        user.setApproved(true);
        return UserDto.from(user);
    }

    /** « Mot de passe oublié » : l'administrateur définit un nouveau mot de passe. */
    @Transactional
    public void resetPassword(CurrentUser admin, long id, String newPassword) {
        admin.requireAdmin();
        find(id).setPasswordHash(passwordEncoder.encode(newPassword));
    }

    /** Supprime un compte (ou refuse une demande d'enseignant). */
    @Transactional
    public void delete(CurrentUser admin, long id) {
        remove(notSelf(admin, id));
    }

    // ===================== Outils =====================

    private AppUser find(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));
    }

    /** L'administrateur ne peut ni changer son propre rôle ni se supprimer (il perdrait l'accès). */
    private AppUser notSelf(CurrentUser admin, long id) {
        admin.requireAdmin();
        if (admin.id() == id) throw ApiException.badRequest("Vous ne pouvez pas modifier votre propre compte administrateur ici.");
        return find(id);
    }

    private void checkPassword(AppUser user, String password) {
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.badRequest("Le mot de passe actuel est incorrect.");
        }
    }

    /** Les tentatives, cours et quiz de l'utilisateur restent dans les autres services (statistiques conservées). */
    private void remove(AppUser user) {
        storage.delete(AVATAR_FOLDER, user.getAvatarFile());
        users.delete(user);
    }

    // [EXPLICATION] Fabrique la réponse de connexion : JWT + durée + infos de l'utilisateur.
    private AuthResponse authResponse(AppUser user) {
        return new AuthResponse(jwtService.createToken(user), jwtService.validitySeconds(), UserDto.from(user));
    }

    /** Code HTTP de l'inscription : 201 si le compte est actif, 202 s'il attend la validation. */
    public static HttpStatus registerStatus(AuthResponse response) {
        return response.token() == null ? HttpStatus.ACCEPTED : HttpStatus.CREATED;
    }
}
