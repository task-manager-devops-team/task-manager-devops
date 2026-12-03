package com.example.backend.history.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.history.repository.TaskHistoryRepository;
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

/** US12 : historique des changements (contrat défini avec le frontend dans la PR #56). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
class HistoryIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TaskRepository taskRepository;
    @Autowired private TaskHistoryRepository historyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository resetTokenRepository;

    private User wiam;

    @BeforeEach
    void seed() {
        taskRepository.deleteAll();
        taskRepository.flush();
        historyRepository.deleteAll();
        resetTokenRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.flush();
        User marwa = new User();
        marwa.setName("Marwa");
        marwa.setEmail("marwa@test.com");
        marwa.setRole(Role.CHEF_PROJET);
        userRepository.save(marwa);
        wiam = new User();
        wiam.setName("Wiam");
        wiam.setEmail("wiam@test.com");
        wiam = userRepository.save(wiam);
    }

    private long createTask(String title) throws Exception {
        String body = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void creationIsRecordedWithAuthorAndDate() throws Exception {
        long id = createTask("Rapport");
        mockMvc.perform(get("/api/history").param("taskId", String.valueOf(id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].action").value("CREATED"))
                .andExpect(jsonPath("$[0].actor").value("Marwa"))
                .andExpect(jsonPath("$[0].taskTitle").value("Rapport"))
                .andExpect(jsonPath("$[0].at").isNotEmpty());
    }

    @Test
    void statusChangeAndAssignmentAreRecordedNewestFirst() throws Exception {
        long id = createTask("Rapport");
        mockMvc.perform(patch("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":" + wiam.getId() + "}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/history").param("taskId", String.valueOf(id)))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].action").value("ASSIGNED"))
                .andExpect(jsonPath("$[0].from").doesNotExist())
                .andExpect(jsonPath("$[0].to").value("Wiam"))
                .andExpect(jsonPath("$[1].action").value("STATUS_CHANGED"))
                .andExpect(jsonPath("$[1].from").value("TODO"))
                .andExpect(jsonPath("$[1].to").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[2].action").value("CREATED"));
    }

    @Test
    void editedFieldsAreListed() throws Exception {
        long id = createTask("Rapport");
        mockMvc.perform(put("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Rapport final\",\"priority\":\"HIGH\",\"status\":\"TODO\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/history").param("taskId", String.valueOf(id)))
                .andExpect(jsonPath("$[0].action").value("UPDATED"))
                .andExpect(jsonPath("$[0].to").value("title,priority"));
    }

    @Test
    void unchangedPutRecordsNothing() throws Exception {
        long id = createTask("Rapport");
        mockMvc.perform(put("/api/tasks/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Rapport\",\"priority\":\"MEDIUM\",\"status\":\"TODO\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/history").param("taskId", String.valueOf(id)))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void archiveRestoreAndDeleteAreRecorded() throws Exception {
        long id = createTask("Rapport");
        mockMvc.perform(patch("/api/tasks/" + id)
                .contentType(MediaType.APPLICATION_JSON).content("{\"archived\":true}"));
        mockMvc.perform(patch("/api/tasks/" + id)
                .contentType(MediaType.APPLICATION_JSON).content("{\"archived\":false}"));
        mockMvc.perform(delete("/api/tasks/" + id)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/history").param("taskId", String.valueOf(id)))
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].action").value("DELETED"))
                .andExpect(jsonPath("$[1].action").value("RESTORED"))
                .andExpect(jsonPath("$[2].action").value("ARCHIVED"));
    }

    @Test
    void globalHistoryContainsAllTasks() throws Exception {
        createTask("A");
        createTask("B");
        mockMvc.perform(get("/api/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].taskTitle").value("B"));
    }

    @Test
    @WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
    void historyIsReservedToProjectManager() throws Exception {
        mockMvc.perform(get("/api/history")).andExpect(status().isForbidden());
    }
}
