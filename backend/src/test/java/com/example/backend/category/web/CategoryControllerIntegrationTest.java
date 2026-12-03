package com.example.backend.category.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.category.domain.Category;
import com.example.backend.category.repository.CategoryRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.repository.TaskRepository;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** US14 : catégories colorées (contrat défini avec le frontend dans la PR #54). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "CHEF_PROJET") // US0 : l'API exige maintenant un utilisateur connecté
class CategoryControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TaskRepository taskRepository;

    private Category bug;
    private Category doc;
    private Task task;

    @BeforeEach
    void seed() {
        taskRepository.deleteAll();
        taskRepository.flush();
        categoryRepository.deleteAll();
        categoryRepository.flush();

        bug = categoryRepository.save(category("Bug", "#d32f2f"));
        doc = categoryRepository.save(category("Documentation", "#1565c0"));

        task = new Task();
        task.setTitle("Corriger le README");
        task.setCategories(Set.of(bug, doc));
        task = taskRepository.save(task);

        Task archived = new Task();
        archived.setTitle("Ancienne tâche");
        archived.setArchived(true);
        archived.setCategories(Set.of(bug));
        taskRepository.save(archived);
    }

    private static Category category(String name, String color) {
        Category c = new Category();
        c.setName(name);
        c.setColor(color);
        return c;
    }

    private static String json(String name, String color) {
        return "{\"name\":\"" + name + "\",\"color\":\"" + color + "\"}";
    }

    @Test
    void listIsSortedByNameAndCountsOnlyNonArchivedTasks() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Bug"))
                .andExpect(jsonPath("$[0].color").value("#d32f2f"))
                .andExpect(jsonPath("$[0].taskCount").value(1))
                .andExpect(jsonPath("$[1].name").value("Documentation"));
    }

    @Test
    void createReturns201() throws Exception {
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("  DevOps  ", "#7b3fa0")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("DevOps"))
                .andExpect(jsonPath("$.color").value("#7b3fa0"))
                .andExpect(jsonPath("$.taskCount").value(0));
    }

    @Test
    void createWithInvalidColorReturns400() throws Exception {
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Urgent", "rouge")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithBlankNameReturns400() throws Exception {
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("  ", "#e65100")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithExistingNameIgnoringCaseReturns409() throws Exception {
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("bug", "#e65100")))
                .andExpect(status().isConflict());
    }

    @Test
    void updateChangesNameAndColor() throws Exception {
        mockMvc.perform(put("/api/categories/" + doc.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Doc", "#00838f")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Doc"))
                .andExpect(jsonPath("$.color").value("#00838f"));
    }

    @Test
    void updateToAnotherCategoryNameReturns409() throws Exception {
        mockMvc.perform(put("/api/categories/" + doc.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("BUG", "#00838f")))
                .andExpect(status().isConflict());
    }

    @Test
    void updateUnknownCategoryReturns404() throws Exception {
        mockMvc.perform(put("/api/categories/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Inconnue", "#00838f")))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesCategoryFromTasksWithoutDeletingThem() throws Exception {
        mockMvc.perform(delete("/api/categories/" + bug.getId()))
                .andExpect(status().isNoContent());

        assertThat(categoryRepository.findById(bug.getId())).isEmpty();
        mockMvc.perform(get("/api/tasks/" + task.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds", hasSize(1)))
                .andExpect(jsonPath("$.categories[0].name").value("Documentation"));
    }

    @Test
    void taskExposesSortedCategories() throws Exception {
        mockMvc.perform(get("/api/tasks/" + task.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds", hasSize(2)))
                .andExpect(jsonPath("$.categories[0].name").value("Bug"))
                .andExpect(jsonPath("$.categories[0].color").value("#d32f2f"))
                .andExpect(jsonPath("$.categories[1].name").value("Documentation"));
    }

    @Test
    void createTaskWithSeveralCategories() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle\",\"categoryIds\":[" + doc.getId() + "," + bug.getId() + "]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categories", hasSize(2)))
                .andExpect(jsonPath("$.categories[0].name").value("Bug"));
    }

    @Test
    void createTaskWithoutCategoriesReturnsEmptyList() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Sans catégorie\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryIds", hasSize(0)))
                .andExpect(jsonPath("$.categories", hasSize(0)));
    }

    @Test
    void createTaskWithUnknownCategoryReturns400() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nouvelle\",\"categoryIds\":[999999]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchReplacesCategoriesAndOtherPatchKeepsThem() throws Exception {
        mockMvc.perform(patch("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryIds\":[" + doc.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds", hasSize(1)));

        mockMvc.perform(patch("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[0].name").value("Documentation"));
    }

    @Test
    void putWithoutCategoryIdsKeepsCategories() throws Exception {
        mockMvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Titre modifié\",\"priority\":\"LOW\",\"status\":\"TODO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds", hasSize(2)));
    }

    @Test
    void putWithEmptyCategoryIdsRemovesThem() throws Exception {
        mockMvc.perform(put("/api/tasks/" + task.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Titre\",\"priority\":\"LOW\",\"status\":\"TODO\",\"categoryIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryIds", hasSize(0)));
    }
}