package com.example.backend.comment.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.comment.domain.TaskComment;
import com.example.backend.comment.repository.TaskCommentRepository;
import com.example.backend.task.domain.Task;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.Role;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** US15 : commenter une tâche. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "wiam@test.com", roles = "MEMBRE")
class CommentIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private TaskRepository taskRepository;
    @Autowired private TaskCommentRepository commentRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository resetTokenRepository;

    private User sara;
    private Task task;

    @BeforeEach
    void seed() {
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        taskRepository.flush();
        resetTokenRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.flush();
        userRepository.save(user("Marwa", "marwa@test.com", Role.CHEF_PROJET));
        userRepository.save(user("Wiam", "wiam@test.com", Role.MEMBRE));
        sara = userRepository.save(user("Sara", "sara@test.com", Role.MEMBRE));
        task = new Task();
        task.setTitle("Rapport");
        task = taskRepository.save(task);
    }

    private static User user(String name, String email, Role role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    private String url() {
        return "/api/tasks/" + task.getId() + "/comments";
    }

    private TaskComment commentBySara(String content) {
        TaskComment c = new TaskComment();
        c.setTask(task);
        c.setAuthor(sara);
        c.setAuthorName(sara.getName());
        c.setContent(content);
        c.setCreatedAt(Instant.now());
        return commentRepository.save(c);
    }

    @Test
    void memberCanCommentWithAuthorAndDate() throws Exception {
        mockMvc.perform(post(url())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"  Je m'en occupe demain  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("Je m'en occupe demain"))
                .andExpect(jsonPath("$.authorName").value("Wiam"))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.taskId").value(task.getId()))
                .andExpect(jsonPath("$.canDelete").value(true));
    }

    @Test
    void listIsChronologicalAndCanDeleteOnlyOwnComments() throws Exception {
        commentBySara("Premier");
        mockMvc.perform(post(url())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Deuxième\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get(url()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].content").value("Premier"))
                .andExpect(jsonPath("$[0].authorName").value("Sara"))
                .andExpect(jsonPath("$[0].canDelete").value(false))
                .andExpect(jsonPath("$[1].content").value("Deuxième"))
                .andExpect(jsonPath("$[1].canDelete").value(true));
    }

    @Test
    void blankOrTooLongCommentIsRejected() throws Exception {
        mockMvc.perform(post(url())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"   \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(url())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"" + "a".repeat(1001) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void commentOnUnknownTaskIs404() throws Exception {
        mockMvc.perform(post("/api/tasks/999999/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Bonjour\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/999999/comments"))
                .andExpect(status().isNotFound());
    }

    @Test
    void authorCanDeleteOwnComment() throws Exception {
        String body = mockMvc.perform(post(url())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"À supprimer\"}"))
                .andReturn().getResponse().getContentAsString();
        Number id = com.jayway.jsonpath.JsonPath.read(body, "$.id");

        mockMvc.perform(delete(url() + "/" + id)).andExpect(status().isNoContent());
        assertThat(commentRepository.count()).isZero();
    }

    @Test
    void memberCannotDeleteSomeoneElsesComment() throws Exception {
        TaskComment comment = commentBySara("Pas à toi");
        mockMvc.perform(delete(url() + "/" + comment.getId())).andExpect(status().isForbidden());
        assertThat(commentRepository.count()).isEqualTo(1);
    }

    @Test
    @WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
    void managerCanDeleteAnyComment() throws Exception {
        TaskComment comment = commentBySara("Hors sujet");
        mockMvc.perform(delete(url() + "/" + comment.getId())).andExpect(status().isNoContent());
        assertThat(commentRepository.count()).isZero();
    }

    @Test
    void deletingACommentOfAnotherTaskIs404() throws Exception {
        TaskComment comment = commentBySara("Ailleurs");
        Task other = new Task();
        other.setTitle("Autre");
        other = taskRepository.save(other);
        mockMvc.perform(delete("/api/tasks/" + other.getId() + "/comments/" + comment.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithAnonymousUser
    void anonymousCannotComment() throws Exception {
        mockMvc.perform(post(url())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Bonjour\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "marwa@test.com", roles = "CHEF_PROJET")
    void deletingTheTaskDeletesItsComments() throws Exception {
        commentBySara("Bientôt orphelin");
        mockMvc.perform(delete("/api/tasks/" + task.getId())).andExpect(status().isNoContent());
        assertThat(commentRepository.count()).isZero();
    }
}
