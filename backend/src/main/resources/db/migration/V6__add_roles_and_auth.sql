-- US0 / US7 : authentification. Migration rétro-compatible : deux colonnes avec valeur par défaut
-- et une nouvelle table (l'ancienne version de l'application ignore simplement ces colonnes).
ALTER TABLE users ADD COLUMN role VARCHAR(20) DEFAULT 'MEMBRE' NOT NULL;
ALTER TABLE users ADD COLUMN active BOOLEAN DEFAULT TRUE NOT NULL;

-- Jetons de réinitialisation du mot de passe (usage unique, durée limitée).
CREATE TABLE password_reset_tokens (
    token      VARCHAR(64) PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_password_reset_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
