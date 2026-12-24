package safemama.communication.dto;

import jakarta.validation.constraints.NotNull;
import safemama.communication.entity.FournisseurCommunication;

/**
 * Permet à l'administrateur en mode dev/test (mock) de simuler une panne Orange/BBG/Plivo
 * pour vérifier le basculement automatique et l'alerte ADM-06. Interdit en production (mode live).
 */
public record SimulerPanneFournisseurRequest(
        @NotNull(message = "Le fournisseur est obligatoire")
        FournisseurCommunication fournisseur,
        boolean panneActive
) {
}
