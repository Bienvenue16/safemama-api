package safemama.communication.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Rappel par appel vocal automatisé via Plivo (PAT-04 / ACC-01 / AGT-08).
 * Envoyé uniquement entre 09h00 et 18h00 (sauf alerte critique urgente si configuré),
 * toujours après le SMS d'information pour les confirmations de rendez-vous.
 * Permet la confirmation par touche DTMF (1 = je viens, 2 = je ne peux pas)
 * et l'escalade vers l'accompagnant après épuisement des tentatives.
 */
@Entity
@DiscriminatorValue("APPEL_VOCAL")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuperBuilder
public class AppelVocal extends Rappel {

    @Enumerated(EnumType.STRING)
    @Column(name = "motif_appel", length = 30)
    private MotifAppel motifAppel;

    /** Script vocal court (<= 30 secondes en français), garanti sans information médicale. */
    @Column(name = "script_vocal", length = 400)
    private String scriptVocal;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "resultat_appel", length = 30)
    private ResultatAppel resultatAppel = ResultatAppel.EN_ATTENTE;

    /** Touche téléphone saisie par la patiente ("1" = confirmé, "2" = refusé). */
    @Column(name = "touche_dtmf", length = 10)
    private String toucheDtmf;

    /** Coordonnées de l'accompagnant à contacter en cas d'échec ou non-réponse de la patiente (ACC-01). */
    @Column(name = "accompagnant_nom", length = 150)
    private String accompagnantNom;

    @Column(name = "accompagnant_telephone", length = 20)
    private String accompagnantTelephone;

    /** Évite de créer plusieurs appels d'escalade vers l'accompagnant pour un même appel patiente. */
    @Builder.Default
    @Column(name = "escalade_effectuee")
    private Boolean escaladeEffectuee = Boolean.FALSE;

    @Override
    public TypeRappel getTypeRappel() {
        return TypeRappel.APPEL_VOCAL;
    }

    public boolean isEscaladeEffectuee() {
        return Boolean.TRUE.equals(this.escaladeEffectuee);
    }
}
