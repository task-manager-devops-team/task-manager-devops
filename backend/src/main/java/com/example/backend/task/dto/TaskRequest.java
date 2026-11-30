package com.example.backend.task.dto;

import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record TaskRequest(
        @NotBlank @Size(max = 120) String title,
        @Size(max = 2000) String description,
        Priority priority,
        LocalDate dueDate,
        TaskStatus status,
        Boolean archived,
        Long assigneeId,
        Long projectId,
        List<Long> categoryIds) {
}