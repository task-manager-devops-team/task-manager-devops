package com.example.backend.reminder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.mail.MailService;
import com.example.backend.reminder.service.ReminderService;
import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** US16 : rappel d'échéance par mail (le serveur mail est simulé). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
class ReminderIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ReminderService reminderService;
    @Autowired private TaskRepository taskRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository resetTokenRepository;

    @MockitoBean private MailService mailService;

    private User marwa;
    private User wiam;
    private final LocalDate today = LocalDate.now();

    @BeforeEach
    void seed() {
        taskRepository.deleteAll();
        taskRepository.flush();
        resetTokenRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.flush();
        marwa = userRepository.save(user("Marwa", "marwa@test.com"));
        wiam = userRepository.save(user("Wiam", "wiam@test.com"));
        given(mailService.send(anyString(), anyString(), anyString())).willReturn(true);
    }

    private static User user(String name, String email) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        return u;
    }

    private Task task(String title, LocalDate due, User assignee, User creator) {
        Task t = new Task();
        t.setTitle(title);
        t.setDueDate(due);
        t.setAssignee(assignee);
        t.setCreatedBy(creator);
        return taskRepository.save(t);
    }

    @Test
    void mailGoesToTheAssigneeOfATaskDueTomorrow() {
        Task t = task("Rapport", today.plusDays(1), wiam, marwa);

        assertThat(reminderService.sendDueReminders()).isEqualTo(1);

        verify(mailService).send(eq("wiam@test.com"), contains("Rapport"), contains("Bonjour Wiam"));
        assertThat(taskRepository.findById(t.getId()).orElseThrow().getReminderSentAt()).isNotNull();
    }

    @Test
    void mailGoesToTheCreatorWhenThereIsNoAssignee() {
        task("Sans responsable", today, null, marwa);

        reminderService.sendDueReminders();

        verify(mailService).send(eq("marwa@test.com"), anyString(), anyString());
    }

    @Test
    void onlyOneReminderPerTask() {
        task("Rapport", today.plusDays(1), wiam, marwa);

        reminderService.sendDueReminders();
        assertThat(reminderService.sendDueReminders()).isZero();

        verify(mailService, times(1)).send(anyString(), anyString(), anyString());
    }

    @Test
    void noReminderForDoneArchivedLaterOrOverdueTasks() {
        Task done = task("Terminée", today, wiam, marwa);
        done.setStatus(TaskStatus.DONE);
        taskRepository.save(done);
        Task archived = task("Archivée", today, wiam, marwa);
        archived.setArchived(true);
        taskRepository.save(archived);
        task("Plus tard", today.plusDays(2), wiam, marwa);
        task("En retard", today.minusDays(1), wiam, marwa);
        task("Sans échéance", null, wiam, marwa);

        assertThat(reminderService.sendDueReminders()).isZero();
        verify(mailService, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void failedMailIsRetriedNextTime() {
        given(mailService.send(anyString(), anyString(), anyString())).willReturn(false);
        Task t = task("Rapport", today, wiam, marwa);

        assertThat(reminderService.sendDueReminders()).isZero();

        assertThat(taskRepository.findById(t.getId()).orElseThrow().getReminderSentAt()).isNull();
    }

    @Test
    void deactivatedRecipientGetsNoMail() {
        wiam.setActive(false);
        userRepository.save(wiam);
        task("Rapport", today, wiam, marwa);

        assertThat(reminderService.sendDueReminders()).isZero();
    }

    @Test
    void remindersEndpointListsMyTasksDueSoonOrOverdue() throws Exception {
        task("Mienne en retard", today.minusDays(2), wiam, marwa);
        task("Mienne demain", today.plusDays(1), wiam, marwa);
        task("Créée par moi, sans responsable", today, null, wiam);
        task("Celle de Marwa", today, marwa, wiam);
        task("Dans une semaine", today.plusDays(7), wiam, marwa);

        mockMvc.perform(get("/api/reminders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].title").value("Mienne en retard"))
                .andExpect(jsonPath("$[0].overdue").value(true))
                .andExpect(jsonPath("$[0].reminderSent").value(false))
                .andExpect(jsonPath("$[1].title").value("Créée par moi, sans responsable"))
                .andExpect(jsonPath("$[1].overdue").value(false))
                .andExpect(jsonPath("$[2].title").value("Mienne demain"))
                .andExpect(jsonPath("$[2].dueDate").value(today.plusDays(1).toString()));
    }

    @Test
    @WithAnonymousUser
    void remindersEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/reminders")).andExpect(status().isUnauthorized());
    }
}
