package com.example.backend.comment.web;

import com.example.backend.comment.dto.CommentRequest;
import com.example.backend.comment.dto.CommentResponse;
import com.example.backend.comment.service.CommentService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** US15 : commentaires d'une tâche. */
@RestController
@RequestMapping("/api/tasks/{taskId}/comments")
public class CommentController {

    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @GetMapping
    public List<CommentResponse> list(@PathVariable Long taskId) {
        return service.list(taskId);
    }

    @PostMapping
    public ResponseEntity<CommentResponse> add(@PathVariable Long taskId, @Valid @RequestBody CommentRequest request) {
        CommentResponse saved = service.add(taskId, request);
        return ResponseEntity.created(URI.create("/api/tasks/" + taskId + "/comments/" + saved.id())).body(saved);
    }

    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long taskId, @PathVariable Long commentId) {
        service.delete(taskId, commentId);
    }
}
