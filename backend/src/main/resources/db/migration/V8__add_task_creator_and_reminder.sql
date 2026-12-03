-- US16 : créateur de la tâche (reçoit le rappel quand la tâche n'a pas de responsable)
ALTER TABLE tasks ADD COLUMN created_by_id BIGINT;
ALTER TABLE tasks ADD CONSTRAINT fk_tasks_created_by
    FOREIGN KEY (created_by_id) REFERENCES users (id) ON DELETE SET NULL;

-- US16 : date d'envoi du rappel d'échéance (NULL = pas encore envoyé ; un seul rappel par tâche)
ALTER TABLE tasks ADD COLUMN reminder_sent_at TIMESTAMP WITH TIME ZONE;
