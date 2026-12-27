package safemama.communication.service;

import safemama.communication.dto.AlerteCritiqueAppelRequest;
import safemama.communication.dto.RappelResponse;

/**
 * Port d'entrée dédié au Module 5 (Chatbot & alertes médicales) :
 * lorsqu'une alerte de gravité CRITIQUE est détectée, le Module 5 appelle ce port
 * pour déclencher immédiatement un appel vocal (sans symptôme ni diagnostic — PAT-09).
 */
public interface AlerteCritiqueAppelPort {

    RappelResponse declencherAppelAlerteCritique(AlerteCritiqueAppelRequest request);
}
