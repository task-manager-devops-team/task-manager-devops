package com.example.backend.stats.web;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.history.repository.TaskHistoryRepository;
import com.example.backend.project.domain.Project;
import com.example.backend.project.repository.ProjectRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.domain.TaskStatus;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.Role;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Tableau de bord : charge par membre, projets, échéances et courbe créées / terminées. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
class StatsDashboardIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TaskRepository taskRepository;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private TaskHistoryRepository historyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository resetTokenRepository;

    private final LocalDate today = LocalDate.now();

    @BeforeEach
    void seed() {
        historyRepository.deleteAll();
        taskRepository.deleteAll();
        taskRepository.flush();
        projectRepository.deleteAll();
        resetTokenRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.flush();
        userRepository.save(user("Marwa", "marwa@test.com", Role.CHEF_PROJET));
        User wiam = userRepository.save(user("Wiam", "wiam@test.com", Role.MEMBRE));
        User sara = userRepository.save(user("Sara", "sara@test.com", Role.MEMBRE));
        Project taskflow = new Project();
        taskflow.setName("Taskflow");
        taskflow = projectRepository.save(taskflow);

        task("T1", wiam, taskflow, TaskStatus.TODO, null, false);
        task("T2", wiam, taskflow, TaskStatus.DONE, null, false);
        task("T3", sara, taskflow, TaskStatus.IN_PROGRESS, null, false);
        task("Due aujourd'hui", null, null, TaskStatus.TODO, today, false);
        task("En retard", wiam, null, TaskStatus.TODO, today.minusDays(1), false);
        task("Archivée", wiam, null, TaskStatus.DONE, null, true);
    }

    private static User user(String name, String email, Role role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    private void task(String title, User assignee, Project project, TaskStatus status, LocalDate due, boolean archived) {
        Task t = new Task();
        t.setTitle(title);
        t.setAssignee(assignee);
        t.setProject(project);
        t.setStatus(status);
        t.setDueDate(due);
        t.setArchived(archived);
        taskRepository.save(t);
    }

    @Test
    void managerSeesTheWholeTeam() throws Exception {
        mockMvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("TEAM"))
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.overdue").value(1))
                .andExpect(jsonPath("$.dueSoon").value(1))
                .andExpect(jsonPath("$.byAssignee", hasSize(4)))
                .andExpect(jsonPath("$.byAssignee[0].name").value("Marwa"))
                .andExpect(jsonPath("$.byAssignee[0].total").value(0))
                .andExpect(jsonPath("$.byAssignee[?(@.name == 'Wiam')].total", hasItem(3)))
                .andExpect(jsonPath("$.byAssignee[?(@.name == 'Wiam')].todo", hasItem(2)))
                .andExpect(jsonPath("$.byAssignee[?(@.name == 'Wiam')].done", hasItem(1)))
                .andExpect(jsonPath("$.byAssignee[?(@.name == 'Sara')].inProgress", hasItem(1)))
                .andExpect(jsonPath("$.byAssignee[3].name").value("Non assigné"))
                .andExpect(jsonPath("$.byAssignee[3].id").value(nullValue()))
                .andExpect(jsonPath("$.byProject", hasSize(2)))
                .andExpect(jsonPath("$.byProject[0].name").value("Taskflow"))
                .andExpect(jsonPath("$.byProject[0].total").value(3))
                .andExpect(jsonPath("$.byProject[0].done").value(1))
                .andExpect(jsonPath("$.byProject[1].name").value("Sans projet"))
                .andExpect(jsonPath("$.byProject[1].total").value(2));
    }

    @Test
    @WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
    void memberSeesOnlyHisOwnTasks() throws Exception {
        mockMvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("MINE"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.overdue").value(1))
                .andExpect(jsonPath("$.dueSoon").value(0))
                .andExpect(jsonPath("$.byStatus.TODO").value(2))
                .andExpect(jsonPath("$.byStatus.DONE").value(1))
                .andExpect(jsonPath("$.byAssignee", hasSize(0)))
                .andExpect(jsonPath("$.byProject[0].name").value("Taskflow"))
                .andExpect(jsonPath("$.byProject[0].total").value(2));
    }

    @Test
    void trendCountsCreatedAndCompletedTasksPerDay() throws Exception {
        String body = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle A\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle B\"}"))
                .andExpect(status().isCreated());
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        mockMvc.perform(patch("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/stats").param("days", "7"))
                .andExpect(jsonPath("$.trend", hasSize(7)))
                .andExpect(jsonPath("$.trend[6].date").value(today.toString()))
                .andExpect(jsonPath("$.trend[6].created").value(2))
                .andExpect(jsonPath("$.trend[6].completed").value(1))
                .andExpect(jsonPath("$.trend[0].date").value(today.minusDays(6).toString()))
                .andExpect(jsonPath("$.trend[0].created").value(0));
    }

    @Test
    void trendPeriodIsKeptBetween7And90Days() throws Exception {
        mockMvc.perform(get("/api/stats")).andExpect(jsonPath("$.trend", hasSize(14)));
        mockMvc.perform(get("/api/stats").param("days", "1")).andExpect(jsonPath("$.trend", hasSize(7)));
        mockMvc.perform(get("/api/stats").param("days", "500")).andExpect(jsonPath("$.trend", hasSize(90)));
    }
}
