package com.example.backend.task.web;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.Role;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Le chef de projet voit toutes les tâches ; un membre ne voit que celles qui lui sont assignées. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
class TaskVisibilityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TaskRepository taskRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository resetTokenRepository;

    private User wiam;

    @BeforeEach
    void seed() {
        taskRepository.deleteAll();
        taskRepository.flush();
        resetTokenRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.flush();
        User marwa = userRepository.save(user("Marwa", "marwa@test.com", Role.CHEF_PROJET));
        wiam = userRepository.save(user("Wiam", "wiam@test.com", Role.MEMBRE));
        User sara = userRepository.save(user("Sara", "sara@test.com", Role.MEMBRE));
        task("Tâche de Wiam", wiam, marwa, false);
        task("Tâche de Sara", sara, marwa, false);
        task("Sans responsable", null, wiam, false);
        task("Archivée de Wiam", wiam, marwa, true);
    }

    private static User user(String name, String email, Role role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    private void task(String title, User assignee, User creator, boolean archived) {
        Task t = new Task();
        t.setTitle(title);
        t.setAssignee(assignee);
        t.setCreatedBy(creator);
        t.setArchived(archived);
        taskRepository.save(t);
    }

    @Test
    void memberSeesOnlyTasksAssignedToHim() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Tâche de Wiam", "Archivée de Wiam")));

        mockMvc.perform(get("/api/tasks").param("archived", "false"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Tâche de Wiam"));
    }

    @Test
    @WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
    void managerSeesAllTasks() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void taskCreatedByAMemberIsAssignedToHimAndAppearsInHisList() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Ma nouvelle tâche\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assigneeId").value(wiam.getId().intValue()))
                .andExpect(jsonPath("$.assigneeName").value("Wiam"));

        mockMvc.perform(get("/api/tasks"))
                .andExpect(jsonPath("$[*].title", hasItem("Ma nouvelle tâche")));
    }

    @Test
    @WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
    void taskCreatedByTheManagerStaysUnassigned() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"À répartir\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assigneeId").value(nullValue()));
    }
}
