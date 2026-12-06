package com.example.backend.monitoring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.example.backend.task.domain.TaskStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TaskMetricsTest {

    @Test
    void exposesTaskCountsByStatusAndOverdue() {
        TaskMetricsRepository repository = mock(TaskMetricsRepository.class);
        given(repository.countByArchivedFalseAndStatus(TaskStatus.TODO)).willReturn(3L);
        given(repository.countByArchivedFalseAndStatus(TaskStatus.IN_PROGRESS)).willReturn(2L);
        given(repository.countByArchivedFalseAndStatus(TaskStatus.DONE)).willReturn(5L);
        given(repository.countByArchivedFalseAndStatusNotAndDueDateBefore(eq(TaskStatus.DONE), any(LocalDate.class)))
                .willReturn(4L);

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        new TaskMetrics(repository).bindTo(registry);

        assertThat(registry.get("taskflow.tasks").tag("status", "TODO").gauge().value()).isEqualTo(3.0);
        assertThat(registry.get("taskflow.tasks").tag("status", "IN_PROGRESS").gauge().value()).isEqualTo(2.0);
        assertThat(registry.get("taskflow.tasks").tag("status", "DONE").gauge().value()).isEqualTo(5.0);
        assertThat(registry.get("taskflow.tasks.overdue").gauge().value()).isEqualTo(4.0);
    }
}