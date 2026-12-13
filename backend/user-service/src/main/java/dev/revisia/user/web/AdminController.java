package dev.revisia.user.web;

import dev.revisia.common.security.CurrentUser;
import dev.revisia.user.dto.AuthDtos.ChangeRoleRequest;
import dev.revisia.user.dto.AuthDtos.ResetPasswordRequest;
import dev.revisia.user.dto.UserDto;
import dev.revisia.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Administration des comptes (rôle ADMIN uniquement, vérifié dans UserService). */
// [EXPLICATION] CONTRÔLEUR REST de l'ADMINISTRATION : /api/admin/users/... (rôle ADMIN vérifié dans
// UserService).
@RestController
@RequestMapping("/api/admin/users")
public class AdminController {

    private final UserService userService;

    public AdminController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserDto> all(CurrentUser admin) {
        return userService.all(admin);
    }

    /** Donner l'accord à un compte enseignant en attente. */
    // [EXPLICATION] PUT /api/admin/users/{id}/approve : valider un compte enseignant.
    @PutMapping("/{id}/approve")
    public UserDto approve(CurrentUser admin, @PathVariable long id) {
        return userService.approve(admin, id);
    }

    @PutMapping("/{id}/role")
    public UserDto changeRole(CurrentUser admin, @PathVariable long id, @Valid @RequestBody ChangeRoleRequest request) {
        return userService.changeRole(admin, id, request.role());
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(CurrentUser admin, @PathVariable long id, @Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(admin, id, request.newPassword());
    }

    /** Supprimer un compte, ou refuser une demande d'enseignant. */
    // [EXPLICATION] DELETE /api/admin/users/{id} : supprimer un compte ou refuser une demande.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(CurrentUser admin, @PathVariable long id) {
        userService.delete(admin, id);
    }
}
