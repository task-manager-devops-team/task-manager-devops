-- US12 : historique des changements. Nouvelle table, sans clé étrangère vers tasks :
-- l'historique d'une tâche supprimée est conservé (piste d'audit).
CREATE TABLE task_history (
    id          BIGSERIAL PRIMARY KEY,
    task_id     BIGINT       NOT NULL,
    task_title  VARCHAR(120) NOT NULL,
    action      VARCHAR(20)  NOT NULL,
    actor       VARCHAR(100) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    from_value  VARCHAR(255),
    to_value    VARCHAR(255)
);

CREATE INDEX idx_task_history_task ON task_history (task_id);
