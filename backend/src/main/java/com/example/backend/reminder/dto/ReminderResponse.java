package com.example.backend.reminder.dto;

import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import java.time.LocalDate;

/** US16 : une tâche de l'utilisateur connecté qui arrive à échéance (ou qui est en retard). */
public record ReminderResponse(
        Long taskId,
        String title,
        LocalDate dueDate,
        TaskStatus status,
        boolean overdue,
        boolean reminderSent) {

    public static ReminderResponse of(Task task, LocalDate today) {
        return new ReminderResponse(task.getId(), task.getTitle(), task.getDueDate(), task.getStatus(),
                task.getDueDate().isBefore(today), task.getReminderSentAt() != null);
    }
}
