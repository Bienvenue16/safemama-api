-- Migration V2 : Module Chatbot & Conseils Educatifs (com.safemama.chatbot)

CREATE TABLE IF NOT EXISTS chatbot_messages (
    id UUID PRIMARY KEY,
    prompt TEXT NOT NULL,
    reponse TEXT,
    session_id VARCHAR(255) NOT NULL,
    utilisateur_id BIGINT NOT NULL,
    role_utilisateur VARCHAR(30) NOT NULL,
    gravite_detectee VARCHAR(30) NOT NULL,
    orientation_csps_effectuee BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_chatbot_session ON chatbot_messages (session_id);
CREATE INDEX IF NOT EXISTS idx_chatbot_utilisateur ON chatbot_messages (utilisateur_id);

CREATE TABLE IF NOT EXISTS messages_educatifs (
    id UUID PRIMARY KEY,
    titre VARCHAR(255) NOT NULL,
    contenu TEXT NOT NULL,
    categorie VARCHAR(100),
    reference_source VARCHAR(255),
    publie BOOLEAN NOT NULL DEFAULT FALSE,
    medecin_auteur_id BIGINT NOT NULL,
    date_publication TIMESTAMP
);
