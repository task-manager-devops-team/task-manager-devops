package com.example.backend.member.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** US9 : gestion des membres (contrat défini avec le frontend dans la PR #52). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
class MemberControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TaskRepository taskRepository;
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

    private static String json(String name, String email, String role) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"role\":\"" + role + "\"}";
    }

    @Test
    @WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
    void everyoneCanListMembers() throws Exception {
        mockMvc.perform(get("/api/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Marwa"))
                .andExpect(jsonPath("$[0].email").value("marwa@test.com"))
                .andExpect(jsonPath("$[0].role").value("CHEF_PROJET"))
                .andExpect(jsonPath("$[0].active").value(true));
    }

    @Test
    void managerAddsMember() throws Exception {
        mockMvc.perform(post("/api/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sara\",\"email\":\"Sara@Test.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("sara@test.com"))
                .andExpect(jsonPath("$.role").value("MEMBRE"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
    void memberCannotAddMember() throws Exception {
        mockMvc.perform(post("/api/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Sara", "sara@test.com", "MEMBRE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void addingExistingEmailReturns409() throws Exception {
        mockMvc.perform(post("/api/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Autre", "WIAM@test.com", "MEMBRE")))
                .andExpect(status().isConflict());
    }

    @Test
    void managerUpdatesMember() throws Exception {
        mockMvc.perform(put("/api/members/" + wiam.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Wiam E.", "wiam@test.com", "CHEF_PROJET")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Wiam E."))
                .andExpect(jsonPath("$.role").value("CHEF_PROJET"));
    }

    @Test
    void managerCannotChangeOwnRole() throws Exception {
        mockMvc.perform(put("/api/members/" + marwa.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Marwa", "marwa@test.com", "MEMBRE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateWithEmailOfAnotherMemberReturns409() throws Exception {
        mockMvc.perform(put("/api/members/" + wiam.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Wiam", "marwa@test.com", "MEMBRE")))
                .andExpect(status().isConflict());
    }

    @Test
    void updateUnknownMemberReturns404() throws Exception {
        mockMvc.perform(put("/api/members/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("X", "x@test.com", "MEMBRE")))
                .andExpect(status().isNotFound());
    }

    @Test
    void managerDeactivatesAndReactivatesMember() throws Exception {
        mockMvc.perform(patch("/api/members/" + wiam.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(patch("/api/members/" + wiam.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void managerCannotDeactivateHimself() throws Exception {
        mockMvc.perform(patch("/api/members/" + marwa.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void activeIsRequired() throws Exception {
        mockMvc.perform(patch("/api/members/" + wiam.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void removingMemberKeepsTasksWithoutAssignee() throws Exception {
        Task task = new Task();
        task.setTitle("Tâche de Wiam");
        task.setAssignee(wiam);
        task = taskRepository.save(task);

        mockMvc.perform(delete("/api/members/" + wiam.getId()))
                .andExpect(status().isNoContent());

        assertThat(userRepository.findById(wiam.getId())).isEmpty();
        mockMvc.perform(get("/api/tasks/" + task.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").doesNotExist());
    }

    @Test
    void managerCannotRemoveHimself() throws Exception {
        mockMvc.perform(delete("/api/members/" + marwa.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
    void memberCannotRemoveMember() throws Exception {
        mockMvc.perform(delete("/api/members/" + marwa.getId()))
                .andExpect(status().isForbidden());
    }
}
