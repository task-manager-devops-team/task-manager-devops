-- US13 : projets. Migration rétro-compatible : nouvelle table et colonne optionnelle,
-- aucune colonne existante n'est modifiée (l'ancienne version de l'application reste compatible).
CREATE TABLE projects (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(80)  NOT NULL UNIQUE,
    description VARCHAR(500)
);

ALTER TABLE tasks ADD COLUMN project_id BIGINT;
ALTER TABLE tasks ADD CONSTRAINT fk_tasks_project
    FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE SET NULL;