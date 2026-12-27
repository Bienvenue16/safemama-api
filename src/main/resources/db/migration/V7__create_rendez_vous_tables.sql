CREATE TABLE IF NOT EXISTS rendez_vous (
    id BIGSERIAL PRIMARY KEY,
    dossier_suivi_id BIGINT NOT NULL,
    csps_id BIGINT NOT NULL,
    patiente_id BIGINT NOT NULL,
    nourrisson_id BIGINT,
    type_rendez_vous VARCHAR(30) NOT NULL,
    type_vaccin VARCHAR(50),
    date_heure_prevue TIMESTAMP NOT NULL,
    statut_contact VARCHAR(30) NOT NULL DEFAULT 'NON_JOINTE',
    statut_confirmation VARCHAR(30) NOT NULL DEFAULT 'NON_CONFIRMEE',
    date_confirmation TIMESTAMP,
    date_rattrapage_proposee TIMESTAMP,
    alerte_immunite BOOLEAN NOT NULL DEFAULT FALSE,
    transmis_asc BOOLEAN NOT NULL DEFAULT FALSE,
    date_transmission_asc TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rendez_vous_csps_id ON rendez_vous (csps_id);
CREATE INDEX IF NOT EXISTS idx_rendez_vous_date_prevue ON rendez_vous (date_heure_prevue);
CREATE INDEX IF NOT EXISTS idx_rendez_vous_statut_contact ON rendez_vous (statut_contact);
CREATE INDEX IF NOT EXISTS idx_rendez_vous_statut_confirmation ON rendez_vous (statut_confirmation);
CREATE INDEX IF NOT EXISTS idx_rendez_vous_transmis_asc ON rendez_vous (transmis_asc);

CREATE TABLE IF NOT EXISTS bilans_visite_asc (
    id BIGSERIAL PRIMARY KEY,
    rendez_vous_id BIGINT NOT NULL,
    asc_id BIGINT NOT NULL,
    statut_visite VARCHAR(30) NOT NULL,
    observations VARCHAR(1000),
    date_enregistrement TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_bilan_asc_rendez_vous
        FOREIGN KEY (rendez_vous_id) REFERENCES rendez_vous (id)
);

CREATE INDEX IF NOT EXISTS idx_bilans_asc_rendez_vous_id ON bilans_visite_asc (rendez_vous_id);
CREATE INDEX IF NOT EXISTS idx_bilans_asc_asc_id ON bilans_visite_asc (asc_id);