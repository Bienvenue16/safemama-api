package safemama.communication.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Rappel par SMS unidirectionnel d'information (PAT-03 / PAT-09).
 * Contenu strictement limité à 160 caractères GSM-7, sans aucune donnée médicale,
 * expédié sous le nom "SafeMama" entre 08h00 et 19h00.
 */
@Entity
@DiscriminatorValue("SMS")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuperBuilder
public class MessageSms extends Rappel {

    public static final String EXPEDITEUR_DEFAUT = "SafeMama";

    @Builder.Default
    @Column(name = "expediteur", length = 20)
    private String expediteur = EXPEDITEUR_DEFAUT;

    @Column(name = "contenu", length = 160)
    private String contenu;

    @Override
    public TypeRappel getTypeRappel() {
        return TypeRappel.SMS;
    }
}
