
package safemama.patiente.controller;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import safemama.patiente.dto.CreateNourrissonRequest;
import safemama.patiente.dto.NourrissonResponse;
import safemama.patiente.service.NourrissonService;
import safemama.security.config.AuthenticatedUser;

@RestController
@RequestMapping("/api/patientes/{mereId}/nourrissons")
@RequiredArgsConstructor
@PreAuthorize("hasRole('AGENT_SANTE')")
public class NourrissonController {

    private final NourrissonService nourrissonService;

    @PostMapping
    public ResponseEntity<NourrissonResponse> creerNourrisson(
            @PathVariable Long mereId,
            @Valid @RequestBody CreateNourrissonRequest request,
            @AuthenticationPrincipal AuthenticatedUser utilisateurConnecte) {

        NourrissonResponse response = nourrissonService.creerNourrisson(
                mereId,
                request,
                utilisateurConnecte
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
