package com.example.backend.history.service;

import com.example.backend.category.domain.Category;
import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import java.time.LocalDate;
import java.util.List;

/** Copie des valeurs d'une tâche avant modification, pour calculer les différences. */
public record TaskSnapshot(String title, String description, Priority priority, LocalDate dueDate,
        TaskStatus status, boolean archived, Long assigneeId, String assigneeName, Long projectId,
        List<Long> categoryIds) {

    public static TaskSnapshot of(Task t) {
        return new TaskSnapshot(t.getTitle(), t.getDescription(), t.getPriority(), t.getDueDate(),
                t.getStatus(), t.isArchived(),
                t.getAssignee() == null ? null : t.getAssignee().getId(),
                t.getAssignee() == null ? null : t.getAssignee().getName(),
                t.getProject() == null ? null : t.getProject().getId(),
                t.getCategories().stream().map(Category::getId).sorted().toList());
    }
}
