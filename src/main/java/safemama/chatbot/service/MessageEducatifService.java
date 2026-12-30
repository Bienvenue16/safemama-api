package safemama.chatbot.service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import safemama.chatbot.dto.MessageEducatifDTO;
import safemama.chatbot.dto.MessageEducatifRequest;
import safemama.chatbot.model.MessageEducatif;
import safemama.security.entity.Utilisateur;
import safemama.security.repository.UtilisateurRepository;
import safemama.chatbot.repository.MessageEducatifRepository;
import safemama.common.exception.ResourceNotFoundException;

/**
 * Gestion CRUD des conseils éducatifs (messages_educatifs).
 *
 * <p>Sémantique de visibilité :</p>
 * <ul>
 *   <li>Administrateur : liste complète (brouillons + publiés)</li>
 *   <li>Autres rôles authentifiés : uniquement les conseils publiés</li>
 * </ul>
 */
@Service
public class MessageEducatifService {

    private final MessageEducatifRepository messageEducatifRepository;
    private final UtilisateurRepository utilisateurRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public MessageEducatifService(MessageEducatifRepository messageEducatifRepository,
                                  @org.springframework.beans.factory.annotation.Qualifier("utilisateurRepository")
                                  UtilisateurRepository utilisateurRepository) {
        this.messageEducatifRepository = messageEducatifRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    @Transactional(readOnly = true)
    public List<MessageEducatifDTO> lister(boolean isAdmin) {
        return messageEducatifRepository.findAll().stream()
                .filter(m -> isAdmin || m.isPublie())
                .sorted(Comparator.comparing(MessageEducatif::getDatePublication,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MessageEducatifDTO consulter(UUID id, boolean isAdmin) {
        MessageEducatif item = messageEducatifRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conseil éducatif introuvable"));

        // Un non-administrateur ne doit pas pouvoir lire un brouillon
        if (!isAdmin && !item.isPublie()) {
            throw new ResourceNotFoundException("Conseil éducatif introuvable");
        }
        return toDTO(item);
    }

    @Transactional
    public MessageEducatifDTO creer(MessageEducatifRequest request, Long auteurId) {
        MessageEducatif entity = new MessageEducatif();
        entity.setTitre(request.titre().trim());
        entity.setContenu(request.contenu().trim());
        entity.setCategorie(request.categorie().trim());
        entity.setReferenceSource(request.referenceSource() != null ? request.referenceSource().trim() : null);
        entity.setPublie(request.publie());
        // L'ID auteur est toujours présent (contrainte NOT NULL) : c'est l'utilisateur connecté.
        entity.setMedecinAuteurId(auteurId);
        entity.setDatePublication(request.publie() ? LocalDateTime.now() : null);

        MessageEducatif saved = messageEducatifRepository.save(entity);
        return toDTO(saved);
    }

    @Transactional
    public MessageEducatifDTO mettreAJour(UUID id, MessageEducatifRequest request) {
        MessageEducatif item = messageEducatifRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conseil éducatif introuvable"));

        item.setTitre(request.titre().trim());
        item.setContenu(request.contenu().trim());
        item.setCategorie(request.categorie().trim());
        item.setReferenceSource(request.referenceSource() != null ? request.referenceSource().trim() : null);
        item.setPublie(request.publie());

        if (!request.publie()) {
            item.setDatePublication(null);
        } else if (item.getDatePublication() == null) {
            item.setDatePublication(LocalDateTime.now());
        }

        MessageEducatif saved = messageEducatifRepository.save(item);
        return toDTO(saved);
    }

    @Transactional
    public void supprimer(UUID id) {
        MessageEducatif item = messageEducatifRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conseil éducatif introuvable"));
        messageEducatifRepository.delete(item);
    }

    private MessageEducatifDTO toDTO(MessageEducatif entity) {
        String auteurNom = null;
        String auteurFonction = null;
        if (entity.getMedecinAuteurId() != null) {
            Utilisateur u = utilisateurRepository.findById(entity.getMedecinAuteurId()).orElse(null);
            if (u != null) {
                auteurNom = (u.getPrenom() != null ? u.getPrenom() + " " : "") + (u.getNom() != null ? u.getNom() : "");
                auteurNom = auteurNom.isBlank() ? null : auteurNom.trim();
                auteurFonction = u.getFonction();
            }
        }
        return new MessageEducatifDTO(
                entity.getId(),
                entity.getTitre(),
                entity.getContenu(),
                entity.getCategorie(),
                entity.getReferenceSource(),
                entity.isPublie(),
                entity.getMedecinAuteurId(),
                entity.getDatePublication(),
                auteurNom,
                auteurFonction
        );
    }
}
