package com.example.backend.task.repository;

import com.example.backend.task.domain.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.TaskStatus;
import java.time.LocalDate;
import java.util.List;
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

    /** US9 : les tâches d'un membre retiré passent sans responsable. */
    @Modifying
    @Query("update Task t set t.assignee = null where t.assignee.id = :userId")
    int unassignUser(@Param("userId") Long userId);

    /** US9 : un membre retiré n'est plus l'auteur de ses tâches (elles restent). */
    @Modifying
    @Query("update Task t set t.createdBy = null where t.createdBy.id = :userId")
    int clearCreator(@Param("userId") Long userId);

    /** US16 : tâches non archivées, pas dans ce statut, dont l'échéance est au plus tard à cette date. */
    List<Task> findByArchivedFalseAndStatusNotAndDueDateLessThanEqualOrderByDueDateAsc(TaskStatus status, LocalDate date);

    /** Tableau de bord : tâches actives de toute l'équipe, ou d'un seul responsable. */
    List<Task> findByArchivedFalse();

    List<Task> findByArchivedFalseAndAssignee_Id(Long assigneeId);

    /** Tableau de bord d'un membre : toutes ses tâches, archivées comprises (pour la courbe). */
    List<Task> findByAssignee_Id(Long assigneeId);

    long countByArchivedFalseAndStatus(TaskStatus status);

    long countByArchivedFalseAndPriority(Priority priority);

    long countByArchivedFalseAndStatusNotAndDueDateBefore(TaskStatus status, LocalDate date);
}