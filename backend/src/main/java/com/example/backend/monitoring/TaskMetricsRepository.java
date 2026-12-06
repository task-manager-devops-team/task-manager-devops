package com.example.backend.monitoring;

import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import java.time.LocalDate;
import org.springframework.data.repository.Repository;

/** Requetes de comptage pour les metriques (sans utilisateur connecte : lues par Prometheus). */
public interface TaskMetricsRepository extends Repository<Task, Long> {

    long countByArchivedFalseAndStatus(TaskStatus status);

    long countByArchivedFalseAndStatusNotAndDueDateBefore(TaskStatus status, LocalDate date);
}