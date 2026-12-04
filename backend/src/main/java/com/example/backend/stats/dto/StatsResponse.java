package com.example.backend.stats.dto;

import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.TaskStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Tableau de bord. scope = TEAM pour le chef de projet (toute l'équipe),
 * MINE pour un membre (seulement les tâches qui lui sont assignées).
 */
public record StatsResponse(
        String scope,
        long total,
        long overdue,
        long dueSoon,
        Map<TaskStatus, Long> byStatus,
        Map<Priority, Long> byPriority,
        List<GroupCount> byAssignee,
        List<GroupCount> byProject,
        List<DayCount> trend) {

    /** Tâches d'un membre ou d'un projet, par statut. id null = « Non assigné » ou « Sans projet ». */
    public record GroupCount(Long id, String name, long total, long todo, long inProgress, long done) {
    }

    /** Une journée de la courbe : tâches créées et tâches passées à « Terminé » ce jour-là. */
    public record DayCount(LocalDate date, long created, long completed) {
    }
}
