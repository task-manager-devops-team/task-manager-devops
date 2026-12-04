package com.example.backend.history.repository;

import com.example.backend.history.domain.TaskHistory;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskHistoryRepository extends JpaRepository<TaskHistory, Long> {

    List<TaskHistory> findAllByOrderByIdDesc();

    List<TaskHistory> findByTaskIdOrderByIdDesc(Long taskId);

    /** Tableau de bord : les événements depuis cette date (courbe créées / terminées). */
    List<TaskHistory> findByOccurredAtGreaterThanEqual(Instant since);
}
