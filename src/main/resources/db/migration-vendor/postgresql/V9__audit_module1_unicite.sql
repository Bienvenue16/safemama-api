-- ============================================================================
-- Migration V9 (PostgreSQL) : Garanties d'unicité au niveau BDD (Audit Module 1)
-- - Point A : une seule règle de calendrier active à la fois (index unique partiel)
-- - Point B : unicité des CSPS insensible à la casse et aux espaces (index fonctionnel)
-- ============================================================================

-- Point A : interdit strictement deux règles de calendrier actives simultanément
CREATE UNIQUE INDEX IF NOT EXISTS uq_regles_calendrier_une_seule_active
    ON regles_calendrier (actif)
    WHERE actif = TRUE;

-- Point B : harmonise la contrainte SQL avec la détection applicative insensible à la casse
CREATE UNIQUE INDEX IF NOT EXISTS uq_csps_nom_localite_ci
    ON csps (LOWER(TRIM(nom)), LOWER(TRIM(localite)));
