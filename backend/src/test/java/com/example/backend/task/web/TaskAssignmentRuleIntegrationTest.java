package com.example.backend.task.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.task.domain.Task;
import com.example.backend.task.repository.TaskRepository;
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

/** US8 : seul le chef de projet peut assigner une tâche ; un membre garde le droit de la modifier. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
class TaskAssignmentRuleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TaskRepository taskRepository;
    @Autowired private UserRepository userRepository;

    private User amine;
    private User sara;
    private Task task;

    @BeforeEach
    void seed() {
        taskRepository.deleteAll();
        taskRepository.flush();
        amine = userRepository.save(user("Amine", "amine-" + System.nanoTime() + "@test.com"));
        sara = userRepository.save(user("Sara", "sara-" + System.nanoTime() + "@test.com"));
        task = new Task();
        task.setTitle("Rapport");
        task.setAssignee(amine);
        task = taskRepository.save(task);
    }

    private static User user(String name, String email) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        return u;
    }

    @Test
    void memberCannotCreateAnAssignedTask() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle\",\"assigneeId\":" + sara.getId() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void memberCanCreateAnUnassignedTask() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
    void managerCanAssign() throws Exception {
        mockMvc.perform(patch("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + sara.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeName").value("Sara"));
    }

    @Test
    void memberCannotChangeAssigneeWithPatch() throws Exception {
        mockMvc.perform(patch("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + sara.getId() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void memberCanChangeStatusAndAssigneeIsKept() throws Exception {
        mockMvc.perform(patch("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeName").value("Amine"));
    }

    @Test
    void memberEditingWithoutAssigneeKeepsIt() throws Exception {
        mockMvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Rapport final\",\"priority\":\"HIGH\",\"status\":\"TODO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Rapport final"))
                .andExpect(jsonPath("$.assigneeName").value("Amine"));
    }

    @Test
    void memberCannotChangeAssigneeWithPut() throws Exception {
        mockMvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Rapport\",\"priority\":\"HIGH\",\"status\":\"TODO\",\"assigneeId\":"
                                + sara.getId() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
    void deactivatedUserCannotReceiveATask() throws Exception {
        sara.setActive(false);
        userRepository.save(sara);
        mockMvc.perform(patch("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + sara.getId() + "}"))
                .andExpect(status().isBadRequest());
    }
}
