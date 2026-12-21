package safemama.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Paramètres du calendrier de suivi saisis par l'administrateur (ADM-04).
 * Toute valeur vide ou négative/nulle est rejetée avec le champ en erreur.
 */
public record RegleCalendrierRequest(
        @NotNull(message = "Le nombre de CPN est obligatoire")
        @Min(value = 1, message = "Le nombre de CPN doit être strictement positif")
        Integer nombreCpn,

        @NotNull(message = "Le nombre de CPN clés est obligatoire")
        @Min(value = 1, message = "Le nombre de CPN clés doit être strictement positif")
        Integer nombreCpnCles,

        @NotNull(message = "L'intervalle entre CPN est obligatoire")
        @Min(value = 1, message = "L'intervalle entre CPN doit être strictement positif")
        Integer intervalleCpnJours,

        @NotNull(message = "L'intervalle entre CPN clés est obligatoire")
        @Min(value = 1, message = "L'intervalle entre CPN clés doit être strictement positif")
        Integer intervalleCpnCleJours,

        @NotNull(message = "Le délai de rattrapage dans le même mois est obligatoire")
        @Min(value = 1, message = "Le délai de rattrapage doit être strictement positif")
        Integer delaiRattrapageMemeMoisJours,

        @NotNull(message = "Le délai de rattrapage hors mois est obligatoire")
        @Min(value = 1, message = "Le délai de rattrapage hors mois doit être strictement positif")
        Integer delaiRattrapageHorsMoisJours,

        @NotNull(message = "Le seuil d'alerte de retard est obligatoire")
        @Min(value = 1, message = "Le seuil d'alerte de retard doit être strictement positif")
        Integer seuilAlerteRetardJours,

        @Size(max = 500, message = "La description ne doit pas dépasser 500 caractères")
        String description
) {
}