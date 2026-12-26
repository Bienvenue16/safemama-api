package com.safemama.chatbot.port;

import com.safemama.chatbot.port.dto.UtilisateurConnecte;

public interface CurrentUserPort {
    UtilisateurConnecte getUtilisateurCourant();
}
