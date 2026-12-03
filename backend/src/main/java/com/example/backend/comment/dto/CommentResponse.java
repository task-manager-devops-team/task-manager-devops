package com.example.backend.comment.dto;

import com.example.backend.comment.domain.TaskComment;
import java.time.Instant;

/**
 * US15 : un commentaire tel que le frontend l'affiche.
 * canDelete est calculé pour l'utilisateur connecté (auteur ou chef de projet).
 */
public record CommentResponse(
        Long id,
        Long taskId,
        String authorName,
        String content,
        Instant createdAt,
        boolean canDelete) {

    public static CommentResponse of(TaskComment comment, boolean canDelete) {
        return new CommentResponse(comment.getId(), comment.getTask().getId(), comment.getAuthorName(),
                comment.getContent(), comment.getCreatedAt(), canDelete);
    }
}
