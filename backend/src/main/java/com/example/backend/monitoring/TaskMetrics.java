package com.example.backend.monitoring;

import com.example.backend.task.domain.TaskStatus;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** Metriques metier : nombre de taches par statut et nombre de taches en retard. */
@Component
public class TaskMetrics implements MeterBinder {

    private final TaskMetricsRepository repository;

    public TaskMetrics(TaskMetricsRepository repository) {
        this.repository = repository;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (TaskStatus status : TaskStatus.values()) {
            Gauge.builder("taskflow.tasks", () -> repository.countByArchivedFalseAndStatus(status))
                    .description("Taches non archivees par statut")
                    .tag("status", status.name())
                    .register(registry);
        }
        Gauge.builder("taskflow.tasks.overdue", () -> repository
                        .countByArchivedFalseAndStatusNotAndDueDateBefore(TaskStatus.DONE, LocalDate.now()))
                .description("Taches non terminees dont l'echeance est depassee")
                .register(registry);
    }
}