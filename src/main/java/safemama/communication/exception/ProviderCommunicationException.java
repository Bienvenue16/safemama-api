package safemama.communication.exception;

import safemama.communication.entity.FournisseurCommunication;

/**
 * Exception interne levée lorsqu'un fournisseur télécom (Orange SMS, BBG SMS, Plivo)
 * renvoie une erreur réseau, d'authentification ou d'indisponibilité.
 * Capturée par l'orchestrateur pour basculer sur le secours (Orange -> BBG) ou planifier une reprise.
 */
public class ProviderCommunicationException extends RuntimeException {

    private final FournisseurCommunication fournisseur;
    private final boolean retryable;

    public ProviderCommunicationException(
            FournisseurCommunication fournisseur,
            String message,
            boolean retryable
    ) {
        super(message);
        this.fournisseur = fournisseur;
        this.retryable = retryable;
    }

    public ProviderCommunicationException(
            FournisseurCommunication fournisseur,
            String message,
            boolean retryable,
            Throwable cause
    ) {
        super(message, cause);
        this.fournisseur = fournisseur;
        this.retryable = retryable;
    }

    public FournisseurCommunication getFournisseur() {
        return fournisseur;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
