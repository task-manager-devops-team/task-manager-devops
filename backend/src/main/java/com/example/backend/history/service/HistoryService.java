package com.example.backend.history.service;

import com.example.backend.auth.service.CurrentUser;
import com.example.backend.history.domain.HistoryAction;
import com.example.backend.history.domain.TaskHistory;
import com.example.backend.history.dto.HistoryResponse;
import com.example.backend.history.repository.TaskHistoryRepository;
import com.example.backend.task.domain.Task;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** US12 : enregistre qui a fait quoi sur les tâches, et quand. */
@Service
public class HistoryService {

    private final TaskHistoryRepository repository;
    private final CurrentUser currentUser;

    public HistoryService(TaskHistoryRepository repository, CurrentUser currentUser) {
        this.repository = repository;
        this.currentUser = currentUser;
    }

    /** Réservé au chef de projet ; le plus récent d'abord. */
    public List<HistoryResponse> list(Long taskId) {
        if (!currentUser.isProjectManager()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Historique réservé au chef de projet");
        }
        List<TaskHistory> events = taskId == null
                ? repository.findAllByOrderByIdDesc()
                : repository.findByTaskIdOrderByIdDesc(taskId);
        return events.stream().map(HistoryResponse::of).toList();
    }

    public void record(Task task, HistoryAction action) {
        record(task, action, null, null);
    }

    public void record(Task task, HistoryAction action, String from, String to) {
        TaskHistory h = new TaskHistory();
        h.setTaskId(task.getId());
        h.setTaskTitle(task.getTitle());
        h.setAction(action);
        h.setActor(currentUser.displayName());
        h.setOccurredAt(Instant.now());
        h.setFromValue(from);
        h.setToValue(to);
        repository.save(h);
    }

    /** Compare la tâche avant / après une modification et enregistre chaque type de changement. */
    public void recordChanges(TaskSnapshot before, Task after) {
        TaskSnapshot now = TaskSnapshot.of(after);
        if (before.status() != now.status()) {
            record(after, HistoryAction.STATUS_CHANGED, before.status().name(), now.status().name());
        }
        if (!Objects.equals(before.assigneeId(), now.assigneeId())) {
            record(after, HistoryAction.ASSIGNED, before.assigneeName(), now.assigneeName());
        }
        if (!before.archived() && now.archived()) record(after, HistoryAction.ARCHIVED);
        if (before.archived() && !now.archived()) record(after, HistoryAction.RESTORED);

        List<String> edited = new ArrayList<>();
        if (!Objects.equals(before.title(), now.title())) edited.add("title");
        if (!Objects.equals(before.description(), now.description())) edited.add("description");
        if (before.priority() != now.priority()) edited.add("priority");
        if (!Objects.equals(before.dueDate(), now.dueDate())) edited.add("dueDate");
        if (!Objects.equals(before.projectId(), now.projectId())) edited.add("projectId");
        if (!Objects.equals(before.categoryIds(), now.categoryIds())) edited.add("categoryIds");
        if (!edited.isEmpty()) {
            record(after, HistoryAction.UPDATED, null, String.join(",", edited));
        }
    }
}
