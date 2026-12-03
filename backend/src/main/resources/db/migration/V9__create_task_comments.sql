-- US15 : commentaires d'une tâche.
-- Supprimer la tâche supprime ses commentaires ; retirer un membre garde ses commentaires
-- (author_id passe à NULL, le nom reste affiché grâce à author_name).
CREATE TABLE task_comments (
    id          BIGSERIAL PRIMARY KEY,
    task_id     BIGINT NOT NULL,
    author_id   BIGINT,
    author_name VARCHAR(100) NOT NULL,
    content     VARCHAR(1000) NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_comment_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_author FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_task_comments_task ON task_comments (task_id);
