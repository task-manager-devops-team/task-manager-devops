package com.example.backend.project.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.project.domain.Project;
import com.example.backend.project.repository.ProjectRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** US13 : projets (contrat défini avec le frontend dans la PR #53). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "CHEF_PROJET") // US0 : l'API exige maintenant un utilisateur connecté
class ProjectControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private TaskRepository taskRepository;

    private Project taskflow;
    private Task active;
    private Task archived;

    @BeforeEach
    void seed() {
        taskRepository.deleteAll();
        taskRepository.flush();
        projectRepository.deleteAll();
        projectRepository.flush();

        taskflow = new Project();
        taskflow.setName("Taskflow");
        taskflow.setDescription("Application");
        taskflow = projectRepository.save(taskflow);

        active = new Task();
        active.setTitle("Page Projets");
        active.setProject(taskflow);
        active = taskRepository.save(active);

        archived = new Task();
        archived.setTitle("Ancienne tâche");
        archived.setProject(taskflow);
        archived.setArchived(true);
        archived = taskRepository.save(archived);
    }

    private String json(String name, String description) {
        String desc = description == null ? "null" : "\"" + description + "\"";
        return "{\"name\":\"" + name + "\",\"description\":" + desc + "}";
    }

    @Test
    void listCountsOnlyNonArchivedTasks() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Taskflow"))
                .andExpect(jsonPath("$[0].description").value("Application"))
                .andExpect(jsonPath("$[0].taskCount").value(1));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("  Pipeline CI/CD  ", "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Pipeline CI/CD"))
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.taskCount").value(0));
    }

    @Test
    void createWithBlankNameReturns400() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("   ", null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithExistingNameIgnoringCaseReturns409() throws Exception {
        mockMvc.perform(post("/api/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("taskflow", null)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateRenamesProject() throws Exception {
        mockMvc.perform(put("/api/projects/" + taskflow.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Taskflow v2", "Nouvelle description")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Taskflow v2"))
                .andExpect(jsonPath("$.taskCount").value(1));
    }

    @Test
    void updateKeepingSameNameIsAllowed() throws Exception {
        mockMvc.perform(put("/api/projects/" + taskflow.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("TASKFLOW", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("TASKFLOW"));
    }

    @Test
    void updateToAnotherProjectNameReturns409() throws Exception {
        Project other = new Project();
        other.setName("Rapport");
        projectRepository.save(other);

        mockMvc.perform(put("/api/projects/" + taskflow.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("rapport", null)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateUnknownProjectReturns404() throws Exception {
        mockMvc.perform(put("/api/projects/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Inconnu", null)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteKeepsTasksWithoutProject() throws Exception {
        mockMvc.perform(delete("/api/projects/" + taskflow.getId()))
                .andExpect(status().isNoContent());

        assertThat(projectRepository.findById(taskflow.getId())).isEmpty();
        assertThat(taskRepository.findById(active.getId())).isPresent();
        mockMvc.perform(get("/api/tasks/" + active.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").doesNotExist());
    }

    @Test
    void deleteUnknownProjectReturns404() throws Exception {
        mockMvc.perform(delete("/api/projects/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void taskExposesProjectIdAndName() throws Exception {
        mockMvc.perform(get("/api/tasks/" + active.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(taskflow.getId()))
                .andExpect(jsonPath("$.projectName").value("Taskflow"));
    }

    @Test
    void createTaskWithProject() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle\",\"projectId\":" + taskflow.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectName").value("Taskflow"));
    }

    @Test
    void createTaskWithUnknownProjectReturns400() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle\",\"projectId\":999999}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchWithNullProjectDetachesTaskButOtherPatchKeepsIt() throws Exception {
        mockMvc.perform(patch("/api/tasks/" + active.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(taskflow.getId()));

        mockMvc.perform(patch("/api/tasks/" + active.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").doesNotExist());
    }
}