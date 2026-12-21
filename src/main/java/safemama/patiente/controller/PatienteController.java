
package safemama.patiente.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import safemama.patiente.dto.CreatePatienteRequest;
import safemama.patiente.dto.PatienteResponse;
import safemama.patiente.service.PatienteService;
import safemama.security.config.AuthenticatedUser;

@RestController
@RequestMapping("/api/patientes")
@RequiredArgsConstructor
public class PatienteController {

    private final PatienteService patienteService;

    @PreAuthorize("hasAnyRole('ADMIN', 'AGENT_SANTE')")
    @PostMapping
    public ResponseEntity<PatienteResponse> creerPatiente(
            @Valid @RequestBody CreatePatienteRequest request,
            @AuthenticationPrincipal AuthenticatedUser utilisateurConnecte) {

        PatienteResponse response = patienteService.creerPatiente(
                request,
                utilisateurConnecte
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);

        
    }

    
}
