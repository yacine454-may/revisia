package dev.revisia.user.web;

import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.user.dto.AuthDtos.AuthResponse;
import dev.revisia.user.dto.AuthDtos.ChangePasswordRequest;
import dev.revisia.user.dto.AuthDtos.DeleteAccountRequest;
import dev.revisia.user.dto.AuthDtos.UpdateProfileRequest;
import dev.revisia.user.dto.UserDto;
import dev.revisia.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

// [EXPLICATION] CONTRÔLEUR REST du profil : /api/users/... (JWT obligatoire).
// Le paramètre « CurrentUser user » = l'utilisateur lu dans le JWT (rempli automatiquement par le module
// common).
@RestController
public class UserController {

    private final UserService userService;
    private final FileStorage storage;

    public UserController(UserService userService, FileStorage storage) {
        this.userService = userService;
        this.storage = storage;
    }

    // [EXPLICATION] GET /api/users/me : mes informations (page Mon profil).
    @GetMapping("/api/users/me")
    public UserDto me(CurrentUser user) {
        return userService.get(user.id());
    }

    /** Page « Mon profil » : nom et e-mail. Renvoie un nouveau JWT (le nom y figure). */
    @PutMapping("/api/users/me")
    public AuthResponse updateProfile(CurrentUser user, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(user.id(), request);
    }

    @PutMapping("/api/users/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(CurrentUser user, @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(user.id(), request);
    }

    /** Supprimer son compte (mot de passe redemandé dans le corps). */
    @DeleteMapping("/api/users/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMe(CurrentUser user, @Valid @RequestBody DeleteAccountRequest request) {
        userService.deleteOwnAccount(user.id(), request.password());
    }

    // [EXPLICATION] PUT /api/users/me/avatar : envoi d'une photo (multipart = envoi de fichier).
    @PutMapping(value = "/api/users/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserDto uploadAvatar(CurrentUser user, @RequestPart("file") MultipartFile file) {
        return userService.updateAvatar(user.id(), file);
    }

    /** Noms de plusieurs utilisateurs : /api/users?ids=4,5,6 (enseignant ou administrateur). */
    // [EXPLICATION] GET /api/users?ids=4,5,6 : noms de plusieurs utilisateurs (enseignant ou admin).
    @GetMapping("/api/users")
    public List<UserDto> byIds(CurrentUser user, @RequestParam List<Long> ids) {
        return userService.byIds(user, ids);
    }

    /** Multimédia : sert les avatars (public, pour pouvoir être utilisé dans une balise img). */
    // [EXPLICATION] GET /api/media/avatars/xxx.png : renvoie l'image (route publique pour les balises <img>).
    @GetMapping("/api/media/avatars/{file}")
    public ResponseEntity<Resource> avatar(@PathVariable String file) {
        return ResponseEntity.ok()
                .contentType(storage.mediaType(file))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)))
                .body(storage.load(UserService.AVATAR_FOLDER, file));
    }
}
