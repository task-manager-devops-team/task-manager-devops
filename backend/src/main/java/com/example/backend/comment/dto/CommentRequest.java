package com.example.backend.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** US15 : corps de POST /api/tasks/{taskId}/comments. */
public record CommentRequest(@NotBlank @Size(max = 1000) String content) {
}
