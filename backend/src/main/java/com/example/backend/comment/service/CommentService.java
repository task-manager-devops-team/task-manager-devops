package com.example.backend.comment.service;

import com.example.backend.auth.service.CurrentUser;
import com.example.backend.comment.domain.TaskComment;
import com.example.backend.comment.dto.CommentRequest;
import com.example.backend.comment.dto.CommentResponse;
import com.example.backend.comment.repository.TaskCommentRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.User;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * US15 : tout utilisateur connecté peut commenter une tâche.
 * Chacun supprime ses propres commentaires ; le chef de projet peut supprimer n'importe lequel.
 */
@Service
public class CommentService {

    private final TaskCommentRepository comments;
    private final TaskRepository tasks;
    private final CurrentUser currentUser;

    public CommentService(TaskCommentRepository comments, TaskRepository tasks, CurrentUser currentUser) {
        this.comments = comments;
        this.tasks = tasks;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long taskId) {
        findTask(taskId);
        Optional<User> me = currentUser.get();
        boolean manager = currentUser.isProjectManager();
        return comments.findByTask_IdOrderByIdAsc(taskId).stream()
                .map(c -> CommentResponse.of(c, manager || isAuthor(c, me)))
                .toList();
    }

    @Transactional
    public CommentResponse add(Long taskId, CommentRequest request) {
        Task task = findTask(taskId);
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setAuthor(currentUser.get().orElse(null));
        comment.setAuthorName(currentUser.displayName());
        comment.setContent(request.content().trim());
        comment.setCreatedAt(Instant.now());
        return CommentResponse.of(comments.save(comment), true);
    }

    @Transactional
    public void delete(Long taskId, Long commentId) {
        TaskComment comment = comments.findById(commentId)
                .filter(c -> c.getTask().getId().equals(taskId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commentaire introuvable"));
        if (!currentUser.isProjectManager() && !isAuthor(comment, currentUser.get())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Vous ne pouvez supprimer que vos propres commentaires");
        }
        comments.delete(comment);
    }

    private Task findTask(Long taskId) {
        return tasks.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tâche introuvable"));
    }

    private static boolean isAuthor(TaskComment comment, Optional<User> me) {
        return comment.getAuthor() != null
                && me.map(user -> user.getId().equals(comment.getAuthor().getId())).orElse(false);
    }
}
