package com.example.backend.task.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.Role;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** US17 : un membre ne supprime que ses propres tâches ; le chef de projet supprime toutes les tâches. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
class TaskDeleteRuleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TaskRepository taskRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository resetTokenRepository;

    private User marwa;
    private User wiam;

    @BeforeEach
    void seed() {
        taskRepository.deleteAll();
        taskRepository.flush();
        resetTokenRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.flush();
        marwa = userRepository.save(user("Marwa", "marwa@test.com", Role.CHEF_PROJET));
        wiam = userRepository.save(user("Wiam", "wiam@test.com", Role.MEMBRE));
    }

    private static User user(String name, String email, Role role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    private Task task(User creator, User assignee) {
        Task t = new Task();
        t.setTitle("Rapport");
        t.setCreatedBy(creator);
        t.setAssignee(assignee);
        return taskRepository.save(t);
    }

    @Test
    void creationRecordsTheCreator() throws Exception {
        String body = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        assertThat(taskRepository.findById(id).orElseThrow().getCreatedBy().getId()).isEqualTo(wiam.getId());
    }

    @Test
    void memberCanDeleteATaskHeCreated() throws Exception {
        Task t = task(wiam, null);
        mockMvc.perform(delete("/api/tasks/" + t.getId())).andExpect(status().isNoContent());
        assertThat(taskRepository.existsById(t.getId())).isFalse();
    }

    @Test
    void memberCanDeleteATaskAssignedToHim() throws Exception {
        Task t = task(marwa, wiam);
        mockMvc.perform(delete("/api/tasks/" + t.getId())).andExpect(status().isNoContent());
    }

    @Test
    void memberCannotDeleteSomeoneElsesTask() throws Exception {
        Task t = task(marwa, marwa);
        mockMvc.perform(delete("/api/tasks/" + t.getId())).andExpect(status().isForbidden());
        assertThat(taskRepository.existsById(t.getId())).isTrue();
    }

    @Test
    @WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
    void managerCanDeleteAnyTask() throws Exception {
        Task t = task(wiam, wiam);
        mockMvc.perform(delete("/api/tasks/" + t.getId())).andExpect(status().isNoContent());
    }
}
