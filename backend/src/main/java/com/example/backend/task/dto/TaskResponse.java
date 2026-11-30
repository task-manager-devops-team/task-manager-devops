package com.example.backend.task.dto;

import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import java.time.LocalDate;
import com.example.backend.category.domain.Category;
import com.example.backend.category.dto.CategoryRef;
import java.util.Comparator;
import java.util.List;

public record TaskResponse(
        Long id,
        String title,
        String description,
        Priority priority,
        LocalDate dueDate,
        TaskStatus status,
        boolean archived,
        Long assigneeId,
        String assigneeName,
        Long projectId,
        String projectName,
        List<Long> categoryIds,
        List<CategoryRef> categories) {

    public static TaskResponse from(Task t) {
        return new TaskResponse(t.getId(), t.getTitle(), t.getDescription(),
                t.getPriority(), t.getDueDate(), t.getStatus(), t.isArchived(),
                t.getAssignee() == null ? null : t.getAssignee().getId(),
                t.getAssignee() == null ? null : t.getAssignee().getName(),
                t.getProject() == null ? null : t.getProject().getId(),
                t.getProject() == null ? null : t.getProject().getName(),
                sorted(t).stream().map(Category::getId).toList(),
                sorted(t).stream().map(CategoryRef::from).toList());
    }

    /** Catégories triées par nom, pour un affichage stable. */
    private static List<Category> sorted(Task t) {
        return t.getCategories().stream()
                .sorted(Comparator.comparing(Category::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}