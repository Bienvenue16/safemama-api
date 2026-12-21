package safemama.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import safemama.admin.dto.JournalAccesResponse;
import safemama.security.service.JournalAccesService;

/**
 * Endpoint d'audit permettant à l'administrateur de consulter le journal des accès (ENF-14).
 */
@RestController
@RequestMapping("/api/v1/admin/journaux-acces")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Administration - Journal des accès", description = "Traçabilité des connexions et actions sensibles (ENF-14)")
public class AdminJournalController {

    private final JournalAccesService journalAccesService;

    @GetMapping
    @Operation(summary = "Consulter le journal des accès (paginé)")
    public ResponseEntity<PagedModel<JournalAccesResponse>> consulter(
            @RequestParam(required = false) Long utilisateurId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(new PagedModel<>(journalAccesService.consulter(utilisateurId, pageable)));
    }
}