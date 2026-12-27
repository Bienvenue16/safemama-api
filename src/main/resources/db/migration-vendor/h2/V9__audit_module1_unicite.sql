-- ============================================================================
-- Migration V9 (H2 - profil test) : Équivalent exact des index uniques PostgreSQL
-- H2 ne supportant pas CREATE UNIQUE INDEX ... WHERE ni LOWER(...) directement,
-- les colonnes générées permettent d'appliquer et tester les mêmes invariants en CI.
-- ============================================================================

-- Point A : une seule règle de calendrier active à la fois (NULL autorisé plusieurs fois)
ALTER TABLE regles_calendrier
    ADD COLUMN actif_unique BOOLEAN GENERATED ALWAYS AS (CASE WHEN actif THEN TRUE ELSE NULL END);

ALTER TABLE regles_calendrier
    ADD CONSTRAINT uq_regles_calendrier_une_seule_active UNIQUE (actif_unique);

-- Point B : unicité des CSPS insensible à la casse et aux espaces
ALTER TABLE csps
    ADD COLUMN nom_normalise VARCHAR(150) GENERATED ALWAYS AS (LOWER(TRIM(nom)));

ALTER TABLE csps
    ADD COLUMN localite_normalisee VARCHAR(150) GENERATED ALWAYS AS (LOWER(TRIM(localite)));

ALTER TABLE csps
    ADD CONSTRAINT uq_csps_nom_localite_ci UNIQUE (nom_normalise, localite_normalisee);
