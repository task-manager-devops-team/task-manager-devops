package com.example.backend.stats.service;

import com.example.backend.auth.service.CurrentUser;
import com.example.backend.history.domain.HistoryAction;
import com.example.backend.history.domain.TaskHistory;
import com.example.backend.history.repository.TaskHistoryRepository;
import com.example.backend.stats.dto.StatsResponse;
import com.example.backend.stats.dto.StatsResponse.DayCount;
import com.example.backend.stats.dto.StatsResponse.GroupCount;
import com.example.backend.task.domain.Priority;
import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Statistiques du tableau de bord.
 * Le chef de projet voit toute l'équipe ; un membre ne voit que les tâches qui lui sont assignées
 * (même règle que la liste des tâches).
 */
@Service
public class StatsService {

    public static final int DEFAULT_DAYS = 14;
    private static final int MIN_DAYS = 7;
    private static final int MAX_DAYS = 90;

    private final TaskRepository tasks;
    private final UserRepository users;
    private final TaskHistoryRepository history;
    private final CurrentUser currentUser;

    public StatsService(TaskRepository tasks, UserRepository users, TaskHistoryRepository history,
            CurrentUser currentUser) {
        this.tasks = tasks;
        this.users = users;
        this.history = history;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public StatsResponse compute() {
        return compute(DEFAULT_DAYS);
    }

    @Transactional(readOnly = true)
    public StatsResponse compute(int days) {
        int period = Math.max(MIN_DAYS, Math.min(MAX_DAYS, days));
        boolean team = currentUser.isProjectManager();
        Long meId = team ? null : currentUser.get().map(User::getId).orElse(-1L);
        List<Task> visible = team ? tasks.findByArchivedFalse() : tasks.findByArchivedFalseAndAssignee_Id(meId);
        LocalDate today = LocalDate.now();

        Map<TaskStatus, Long> byStatus = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) byStatus.put(status, 0L);
        Map<Priority, Long> byPriority = new EnumMap<>(Priority.class);
        for (Priority priority : Priority.values()) byPriority.put(priority, 0L);
        long overdue = 0;
        long dueSoon = 0;
        for (Task task : visible) {
            if (task.getStatus() != null) byStatus.merge(task.getStatus(), 1L, Long::sum);
            if (task.getPriority() != null) byPriority.merge(task.getPriority(), 1L, Long::sum);
            if (task.getStatus() != TaskStatus.DONE && task.getDueDate() != null) {
                if (task.getDueDate().isBefore(today)) {
                    overdue++;
                } else if (!task.getDueDate().isAfter(today.plusDays(1))) {
                    dueSoon++;
                }
            }
        }

        return new StatsResponse(team ? "TEAM" : "MINE", visible.size(), overdue, dueSoon, byStatus, byPriority,
                team ? byAssignee(visible) : List.of(), byProject(visible), trend(period, today, team, meId));
    }

    /** Charge de travail : chaque membre actif (même sans tâche), puis les tâches sans responsable. */
    private List<GroupCount> byAssignee(List<Task> visible) {
        Map<Long, List<Task>> grouped = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (User user : users.findAllByActiveTrueOrderByNameAsc()) {
            grouped.put(user.getId(), new ArrayList<>());
            names.put(user.getId(), user.getName());
        }
        List<Task> unassigned = new ArrayList<>();
        for (Task task : visible) {
            User assignee = task.getAssignee();
            if (assignee == null) {
                unassigned.add(task);
            } else {
                grouped.computeIfAbsent(assignee.getId(), id -> new ArrayList<>()).add(task);
                names.putIfAbsent(assignee.getId(), assignee.getName());
            }
        }
        List<GroupCount> result = new ArrayList<>();
        grouped.forEach((id, list) -> result.add(group(id, names.get(id), list)));
        if (!unassigned.isEmpty()) result.add(group(null, "Non assigné", unassigned));
        return result;
    }

    /** Tâches par projet, du plus chargé au moins chargé, puis les tâches sans projet. */
    private static List<GroupCount> byProject(List<Task> visible) {
        Map<Long, List<Task>> grouped = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        List<Task> withoutProject = new ArrayList<>();
        for (Task task : visible) {
            if (task.getProject() == null) {
                withoutProject.add(task);
            } else {
                grouped.computeIfAbsent(task.getProject().getId(), id -> new ArrayList<>()).add(task);
                names.putIfAbsent(task.getProject().getId(), task.getProject().getName());
            }
        }
        List<GroupCount> result = new ArrayList<>();
        grouped.forEach((id, list) -> result.add(group(id, names.get(id), list)));
        result.sort(Comparator.comparingLong(GroupCount::total).reversed());
        if (!withoutProject.isEmpty()) result.add(group(null, "Sans projet", withoutProject));
        return result;
    }

    private static GroupCount group(Long id, String name, List<Task> list) {
        long todo = list.stream().filter(t -> t.getStatus() == TaskStatus.TODO).count();
        long inProgress = list.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        long done = list.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();
        return new GroupCount(id, name, list.size(), todo, inProgress, done);
    }

    /**
     * Courbe sur les derniers jours, lue dans l'historique (US12) :
     * créées = événements CREATED, terminées = changements de statut vers DONE.
     */
    private List<DayCount> trend(int period, LocalDate today, boolean team, Long meId) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate start = today.minusDays(period - 1L);
        Instant since = start.atStartOfDay(zone).toInstant();
        Set<Long> scope = team ? null
                : tasks.findByAssignee_Id(meId).stream().map(Task::getId).collect(Collectors.toSet());

        long[] created = new long[period];
        long[] completed = new long[period];
        for (TaskHistory event : history.findByOccurredAtGreaterThanEqual(since)) {
            if (scope != null && !scope.contains(event.getTaskId())) continue;
            long index = ChronoUnit.DAYS.between(start, LocalDate.ofInstant(event.getOccurredAt(), zone));
            if (index < 0 || index >= period) continue;
            if (event.getAction() == HistoryAction.CREATED) {
                created[(int) index]++;
            } else if (event.getAction() == HistoryAction.STATUS_CHANGED && "DONE".equals(event.getToValue())) {
                completed[(int) index]++;
            }
        }
        List<DayCount> result = new ArrayList<>();
        for (int i = 0; i < period; i++) {
            result.add(new DayCount(start.plusDays(i), created[i], completed[i]));
        }
        return result;
    }
}
