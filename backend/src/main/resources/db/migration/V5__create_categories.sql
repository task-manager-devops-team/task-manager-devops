-- US14 : catégories colorées. Migration rétro-compatible : deux nouvelles tables,
-- aucune colonne existante n'est modifiée.
CREATE TABLE categories (
    id    BIGSERIAL PRIMARY KEY,
    name  VARCHAR(40) NOT NULL UNIQUE,
    color VARCHAR(7)  NOT NULL
);

-- Table de liaison : une tâche peut avoir plusieurs catégories, et inversement.
CREATE TABLE task_categories (
    task_id     BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    PRIMARY KEY (task_id, category_id),
    CONSTRAINT fk_task_categories_task
        FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_categories_category
        FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE CASCADE
);