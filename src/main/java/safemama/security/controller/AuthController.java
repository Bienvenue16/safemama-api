package safemama.security.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import safemama.security.config.AuthenticatedUser;
import safemama.security.dto.ChangePasswordRequest;
import safemama.security.dto.LoginRequest;
import safemama.security.dto.LoginResponse;
import safemama.security.dto.UserProfileResponse;
import safemama.security.service.AuthService;

/**
 * Endpoints REST d'authentification et de gestion de session (JWT).
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentification", description = "Connexion, profil courant, déconnexion et mot de passe")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Connexion utilisateur", description = "Authentifie par téléphone (+226) ou e-mail et retourne un JWT")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.login(request, extractClientIp(httpRequest)));
    }

    @GetMapping("/me")
    @Operation(summary = "Profil connecté", description = "Retourne le profil de l'utilisateur authentifié")
    public ResponseEntity<UserProfileResponse> me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(authService.getCurrentProfile(currentUser.id()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Déconnexion", description = "Révoque immédiatement tous les tokens JWT actifs de l'utilisateur")
    public ResponseEntity<Void> logout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            HttpServletRequest httpRequest
    ) {
        authService.logout(currentUser.id(), extractClientIp(httpRequest));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    @Operation(summary = "Changer le mot de passe", description = "Met à jour le mot de passe (Argon2id) et révoque les anciennes sessions")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        authService.changePassword(currentUser.id(), request, extractClientIp(httpRequest));
        return ResponseEntity.noContent().build();
    }

    /**
     * Récupère l'IP réelle du client (gère aussi le cas d'un reverse proxy via X-Forwarded-For).
     */
    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}