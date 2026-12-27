ALTER TABLE consultations
ADD COLUMN echeance_id BIGINT;

ALTER TABLE consultations
ADD CONSTRAINT fk_consultations_echeance
FOREIGN KEY (echeance_id)
REFERENCES echeances_suivi(id);