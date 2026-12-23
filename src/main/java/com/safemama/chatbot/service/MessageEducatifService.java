package com.safemama.chatbot.service;

import com.safemama.chatbot.dto.MessageEducatifDTO;
import com.safemama.chatbot.model.MessageEducatif;
import com.safemama.chatbot.model.RoleUtilisateur;
import com.safemama.chatbot.port.CurrentUserPort;
import com.safemama.chatbot.port.dto.UtilisateurConnecte;
import com.safemama.chatbot.repository.MessageEducatifRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class MessageEducatifService {

    private final MessageEducatifRepository repository;
    private final CurrentUserPort currentUserPort;

    public MessageEducatifService(MessageEducatifRepository repository, CurrentUserPort currentUserPort) {
        this.repository = repository;
        this.currentUserPort = currentUserPort;
    }

    @Transactional(readOnly = true)
    public List<MessageEducatifDTO> lister() {
        UtilisateurConnecte user = currentUserPort.getUtilisateurCourant();
        List<MessageEducatif> items = (user.role() == RoleUtilisateur.PATIENTE || user.role() == RoleUtilisateur.AGENT)
                ? repository.findByPublieTrue()
                : repository.findAll();
        return items.stream().map(this::toDTO).toList();
    }

    @Transactional
    public MessageEducatifDTO creer(MessageEducatifDTO dto) {
        UtilisateurConnecte user = currentUserPort.getUtilisateurCourant();
        if (user.role() != RoleUtilisateur.MEDECIN && user.role() != RoleUtilisateur.ADMIN) {
            throw new AccessDeniedException("Seuls les médecins et administrateurs peuvent créer un conseil.");
        }
        MessageEducatif entity = new MessageEducatif();
        entity.setTitre(dto.titre());
        entity.setContenu(dto.contenu());
        entity.setCategorie(dto.categorie());
        entity.setReferenceSource(dto.referenceSource());
        boolean publie = dto.publie();
        entity.setPublie(publie);
        entity.setMedecinAuteurId(user.id());
        if (publie) {
            entity.setDatePublication(LocalDateTime.now());
        }
        return toDTO(repository.save(entity));
    }

    @Transactional
    public MessageEducatifDTO mettreAJour(UUID id, MessageEducatifDTO dto) {
        UtilisateurConnecte user = currentUserPort.getUtilisateurCourant();
        MessageEducatif entity = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Conseil éducatif introuvable : " + id));
        if (user.role() == RoleUtilisateur.MEDECIN && !entity.getMedecinAuteurId().equals(user.id())) {
            throw new AccessDeniedException("Un médecin ne peut modifier que ses propres brouillons.");
        }
        entity.setTitre(dto.titre());
        entity.setContenu(dto.contenu());
        entity.setCategorie(dto.categorie());
        entity.setReferenceSource(dto.referenceSource());
        if (user.role() == RoleUtilisateur.ADMIN || user.role() == RoleUtilisateur.MEDECIN) {
            if (dto.publie() && !entity.isPublie()) {
                entity.setDatePublication(LocalDateTime.now());
            }
            entity.setPublie(dto.publie());
        }
        return toDTO(repository.save(entity));
    }

    @Transactional
    public void supprimer(UUID id) {
        repository.deleteById(id);
    }

    public MessageEducatifDTO toDTO(MessageEducatif entity) {
        return new MessageEducatifDTO(
                entity.getId(),
                entity.getTitre(),
                entity.getContenu(),
                entity.getCategorie(),
                entity.getReferenceSource(),
                entity.isPublie(),
                entity.getMedecinAuteurId(),
                entity.getDatePublication()
        );
    }
}
