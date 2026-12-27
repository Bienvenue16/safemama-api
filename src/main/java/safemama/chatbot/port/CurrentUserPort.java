package safemama.chatbot.port;

import safemama.chatbot.port.dto.UtilisateurConnecte;

public interface CurrentUserPort {
    UtilisateurConnecte getUtilisateurCourant();
}
