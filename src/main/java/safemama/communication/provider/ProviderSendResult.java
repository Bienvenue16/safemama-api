package safemama.communication.provider;

import safemama.communication.entity.FournisseurCommunication;

/**
 * Résultat normalisé d'un envoi auprès d'un fournisseur télécom (SMS ou appel vocal).
 */
public record ProviderSendResult(
        FournisseurCommunication fournisseur,
        String referenceExterne,
        boolean basculementSecours
) {
}
