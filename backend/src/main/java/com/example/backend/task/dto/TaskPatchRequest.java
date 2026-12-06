package com.example.backend.task.dto;

import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.TaskStatus;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public class TaskPatchRequest {

    @Pattern(regexp = "\\s*\\S.*", message = "must not be blank")
    @Size(max = 120)
    private String title;

    @Size(max = 2000)
    private String description;

    private Priority priority;
    private LocalDate dueDate;
    private TaskStatus status;
    private Boolean archived;
    private Long assigneeId;
    private boolean assigneeIdProvided;
    private Long projectId;
    private boolean projectIdProvided;
    private List<Long> categoryIds;
    private boolean categoryIdsProvided;

    public String title() { return title; }
    public String description() { return description; }
    public Priority priority() { return priority; }
    public LocalDate dueDate() { return dueDate; }
    public TaskStatus status() { return status; }
    public Boolean archived() { return archived; }
    public Long assigneeId() { return assigneeId; }
    public boolean assigneeIdProvided() { return assigneeIdProvided; }
    public Long projectId() { return projectId; }
    public boolean projectIdProvided() { return projectIdProvided; }
    public List<Long> categoryIds() { return categoryIds; }
    public boolean categoryIdsProvided() { return categoryIdsProvided; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public void setStatus(TaskStatus status) { this.status = status; }
    public void setArchived(Boolean archived) { this.archived = archived; }

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
        this.assigneeIdProvided = true;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
        this.projectIdProvided = true;
    }

    public void setCategoryIds(List<Long> categoryIds) {
        this.categoryIds = categoryIds;
        this.categoryIdsProvided = true;
    }
}