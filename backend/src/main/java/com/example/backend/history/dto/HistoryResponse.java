package com.example.backend.history.dto;

import com.example.backend.history.domain.TaskHistory;
import java.time.Instant;

/** Contrat défini avec le frontend (PR #56) : {id, taskId, taskTitle, action, actor, at, from, to}. */
public record HistoryResponse(Long id, Long taskId, String taskTitle, String action, String actor,
        Instant at, String from, String to) {

    public static HistoryResponse of(TaskHistory h) {
        return new HistoryResponse(h.getId(), h.getTaskId(), h.getTaskTitle(), h.getAction().name(),
                h.getActor(), h.getOccurredAt(), h.getFromValue(), h.getToValue());
    }
}
