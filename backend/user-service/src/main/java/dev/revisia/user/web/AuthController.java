package dev.revisia.user.web;

import dev.revisia.user.dto.AuthDtos.AuthResponse;
import dev.revisia.user.dto.AuthDtos.LoginRequest;
import dev.revisia.user.dto.AuthDtos.RegisterRequest;
import dev.revisia.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST public (pas de JWT requis). */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /** 201 + JWT pour un étudiant ; 202 sans JWT pour un enseignant (en attente de l'administrateur). */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = userService.register(request);
        return ResponseEntity.status(UserService.registerStatus(response)).body(response);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }
}
