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
import safemama.security.dto.ResetPasswordConfirmRequest;
import safemama.security.dto.ResetPasswordRequest;
import safemama.security.dto.ResetPasswordResponse;
import safemama.security.dto.UserProfileResponse;
import safemama.security.service.AuthService;
import safemama.security.service.PasswordResetService;

/**
 * Endpoints REST d'authentification et de gestion de session (JWT).
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentification", description = "Connexion, profil courant, déconnexion et mot de passe")
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/login")
    @Operation(summary = "Connexion utilisateur", description = "Authentifie par téléphone (+226) ou e-mail et retourne un JWT")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.login(request, httpRequest.getRemoteAddr()));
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
        authService.logout(currentUser.id(), httpRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password/request")
    @Operation(summary = "Demander une réinitialisation de mot de passe", description = "Génère un jeton à usage unique (SHA-256, 30 min). Aucun envoi automatique n'est effectué : aucun fournisseur d'envoi d'e-mail/SMS n'est configuré. La réponse est identique qu'un compte existe ou non.")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Demande enregistrée (ou identifiant inconnu)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Identifiant invalide"),
    })
    public ResponseEntity<ResetPasswordResponse> requestReset(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        passwordResetService.requestReset(request.identifiant(), httpRequest.getRemoteAddr());
        return ResponseEntity.ok(new ResetPasswordResponse(
                "Si le compte existe, une demande de réinitialisation de mot de passe a été enregistrée. Aucun message n'a été transmis automatiquement : aucun fournisseur d'envoi d'e-mail/SMS n'est configuré."
        ));
    }

    @PostMapping("/reset-password/confirm")
    @Operation(summary = "Confirmer la réinitialisation de mot de passe", description = "Valide le jeton à usage unique et applique le nouveau mot de passe puis révoque les sessions actives")
    @io.swagger.v3.oas.annotations.responses.ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Mot de passe réinitialisé"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Jeton invalide, expiré ou déjà utilisé"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Compte désactivé"),
    })
    public ResponseEntity<ResetPasswordResponse> confirmReset(
            @Valid @RequestBody ResetPasswordConfirmRequest request,
            HttpServletRequest httpRequest
    ) {
        passwordResetService.confirmReset(request.token(), request.nouveauMotDePasse(), httpRequest.getRemoteAddr());
        return ResponseEntity.ok(new ResetPasswordResponse("Le mot de passe a été réinitialisé."));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Changer le mot de passe", description = "Met à jour le mot de passe (Argon2id) et révoque les anciennes sessions")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        authService.changePassword(currentUser.id(), request, httpRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }
}