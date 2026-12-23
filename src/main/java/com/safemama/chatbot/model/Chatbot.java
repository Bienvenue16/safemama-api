package com.safemama.chatbot.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "chatbot_messages", indexes = {
        @Index(name = "idx_chatbot_session", columnList = "sessionId"),
        @Index(name = "idx_chatbot_utilisateur", columnList = "utilisateurId")
})
public class Chatbot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String prompt;

    @Column(columnDefinition = "TEXT")
    private String reponse;

    @Column(nullable = false)
    private String sessionId;

    @Column(nullable = false)
    private Long utilisateurId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoleUtilisateur roleUtilisateur;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NiveauGravite graviteDetectee;

    @Column(nullable = false)
    private boolean orientationCspsEffectuee;

    @Column(nullable = false)
    private LocalDateTime dateCreation;

    public Chatbot() {
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }

    public String getReponse() { return reponse; }
    public void setReponse(String reponse) { this.reponse = reponse; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public Long getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(Long utilisateurId) { this.utilisateurId = utilisateurId; }

    public RoleUtilisateur getRoleUtilisateur() { return roleUtilisateur; }
    public void setRoleUtilisateur(RoleUtilisateur roleUtilisateur) { this.roleUtilisateur = roleUtilisateur; }

    public NiveauGravite getGraviteDetectee() { return graviteDetectee; }
    public void setGraviteDetectee(NiveauGravite graviteDetectee) { this.graviteDetectee = graviteDetectee; }

    public boolean isOrientationCspsEffectuee() { return orientationCspsEffectuee; }
    public void setOrientationCspsEffectuee(boolean orientationCspsEffectuee) { this.orientationCspsEffectuee = orientationCspsEffectuee; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}
