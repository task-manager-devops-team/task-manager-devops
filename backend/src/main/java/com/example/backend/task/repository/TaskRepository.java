package com.example.backend.task.repository;

import com.example.backend.task.domain.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.TaskStatus;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {
    long countByArchivedFalse();

    long countByProject_IdAndArchivedFalse(Long projectId);

    /** US13 : détache les tâches d'un projet avant sa suppression. */
    @Modifying
    @Query("update Task t set t.project = null where t.project.id = :projectId")
    int detachProject(@Param("projectId") Long projectId);

    /** US14 : nombre de tâches non archivées qui portent une catégorie. */
    @Query("select count(t) from Task t join t.categories c where c.id = :categoryId and t.archived = false")
    long countActiveByCategory(@Param("categoryId") Long categoryId);

    long countByArchivedFalseAndStatus(TaskStatus status);

    long countByArchivedFalseAndPriority(Priority priority);

    long countByArchivedFalseAndStatusNotAndDueDateBefore(TaskStatus status, LocalDate date);
}