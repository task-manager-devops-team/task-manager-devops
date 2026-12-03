package com.example.backend.reminder.service;

import com.example.backend.auth.service.CurrentUser;
import com.example.backend.mail.MailService;
import com.example.backend.reminder.dto.ReminderResponse;
import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.User;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * US16 : rappel d'échéance.
 * - tâches non terminées et non archivées dont l'échéance tombe dans les 24 h (aujourd'hui ou demain) ;
 * - le mail part au responsable, ou au créateur si la tâche n'a pas de responsable ;
 * - un seul rappel par tâche (reminder_sent_at) ; si l'envoi échoue, on réessaie au passage suivant.
 */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<TaskStatus, String> STATUS_LABELS =
            Map.of(TaskStatus.TODO, "À faire", TaskStatus.IN_PROGRESS, "En cours", TaskStatus.DONE, "Terminé");

    private final TaskRepository tasks;
    private final MailService mail;
    private final CurrentUser currentUser;
    private final String frontendUrl;

    public ReminderService(TaskRepository tasks, MailService mail, CurrentUser currentUser,
            @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.tasks = tasks;
        this.mail = mail;
        this.currentUser = currentUser;
        this.frontendUrl = frontendUrl;
    }

    /** Appelé par le job planifié ; renvoie le nombre de rappels envoyés. */
    @Transactional
    public int sendDueReminders() {
        LocalDate today = LocalDate.now();
        int sent = 0;
        for (Task task : openTasksDueBy(today.plusDays(1))) {
            if (task.getDueDate().isBefore(today) || task.getReminderSentAt() != null) continue;
            User to = recipient(task);
            if (to == null || !to.isActive()) continue;
            if (mail.send(to.getEmail(), subject(task), body(task, to))) {
                task.setReminderSentAt(Instant.now());
                sent++;
            }
        }
        if (sent > 0) log.info("Rappels d'échéance envoyés : {}", sent);
        return sent;
    }

    /** GET /api/reminders : mes tâches dues dans les 24 h ou en retard (même destinataire que le mail). */
    @Transactional(readOnly = true)
    public List<ReminderResponse> mine() {
        LocalDate today = LocalDate.now();
        return currentUser.get()
                .map(me -> openTasksDueBy(today.plusDays(1)).stream()
                        .filter(task -> isRecipient(task, me))
                        .map(task -> ReminderResponse.of(task, today))
                        .toList())
                .orElse(List.of());
    }

    private List<Task> openTasksDueBy(LocalDate date) {
        return tasks.findByArchivedFalseAndStatusNotAndDueDateLessThanEqualOrderByDueDateAsc(TaskStatus.DONE, date);
    }

    /** Le responsable, sinon le créateur de la tâche. */
    static User recipient(Task task) {
        return task.getAssignee() != null ? task.getAssignee() : task.getCreatedBy();
    }

    private static boolean isRecipient(Task task, User me) {
        User to = recipient(task);
        return to != null && to.getId().equals(me.getId());
    }

    private static String subject(Task task) {
        return "Rappel : la tâche « " + task.getTitle() + " » arrive à échéance";
    }

    private String body(Task task, User to) {
        return "Bonjour " + to.getName() + ",\n\n"
                + "La tâche « " + task.getTitle() + " » arrive à échéance le " + task.getDueDate().format(DATE) + ".\n"
                + "Statut actuel : " + STATUS_LABELS.get(task.getStatus()) + ".\n\n"
                + "Ouvrir la tâche : " + frontendUrl + "/tasks/" + task.getId() + "/edit\n\n"
                + "-- Taskflow";
    }
}
