package com.example.backend.history.repository;

import com.example.backend.history.domain.TaskHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskHistoryRepository extends JpaRepository<TaskHistory, Long> {

    List<TaskHistory> findAllByOrderByIdDesc();

    List<TaskHistory> findByTaskIdOrderByIdDesc(Long taskId);
}
