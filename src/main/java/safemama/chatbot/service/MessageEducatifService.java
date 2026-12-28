package safemama.chatbot.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import safemama.chatbot.dto.MessageEducatifDTO;
import safemama.chatbot.model.MessageEducatif;
import safemama.chatbot.model.RoleUtilisateur;
import safemama.chatbot.port.CurrentUserPort;
import safemama.chatbot.port.dto.UtilisateurConnecte;
import safemama.chatbot.repository.MessageEducatifRepository;
import safemama.common.exception.BusinessException;
import safemama.common.exception.ResourceNotFoundException;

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
            throw new AccessDeniedException("Seuls les agents de santé et administrateurs peuvent créer un conseil.");
        }
        validerChamps(dto);

        MessageEducatif entity = new MessageEducatif();
        entity.setTitre(dto.titre().trim());
        entity.setContenu(dto.contenu().trim());
        entity.setCategorie(dto.categorie() != null ? dto.categorie().trim() : null);
        entity.setReferenceSource(dto.referenceSource() != null ? dto.referenceSource().trim() : null);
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
                .orElseThrow(() -> new ResourceNotFoundException("Conseil éducatif introuvable : " + id));
        if (user.role() == RoleUtilisateur.MEDECIN && !entity.getMedecinAuteurId().equals(user.id())) {
            throw new AccessDeniedException("Un agent de santé ne peut modifier que ses propres brouillons.");
        }
        validerChamps(dto);

        entity.setTitre(dto.titre().trim());
        entity.setContenu(dto.contenu().trim());
        entity.setCategorie(dto.categorie() != null ? dto.categorie().trim() : null);
        entity.setReferenceSource(dto.referenceSource() != null ? dto.referenceSource().trim() : null);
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
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Conseil éducatif introuvable : " + id);
        }
        repository.deleteById(id);
    }

    private void validerChamps(MessageEducatifDTO dto) {
        if (dto == null || dto.titre() == null || dto.titre().isBlank()) {
            throw new BusinessException("Le titre du conseil éducatif est obligatoire.");
        }
        if (dto.contenu() == null || dto.contenu().isBlank()) {
            throw new BusinessException("Le contenu du conseil éducatif est obligatoire.");
        }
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
