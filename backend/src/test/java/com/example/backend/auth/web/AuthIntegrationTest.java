package com.example.backend.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.backend.auth.domain.PasswordResetToken;
import com.example.backend.auth.repository.PasswordResetTokenRepository;
import com.example.backend.task.repository.TaskRepository;
import com.example.backend.user.domain.User;
import com.example.backend.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** US0 : authentification JWT de bout en bout, sans utilisateur simulé. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private PasswordResetTokenRepository resetTokenRepository;
    @Autowired private JwtDecoder jwtDecoder;

    @BeforeEach
    void clean() {
        taskRepository.deleteAll();
        taskRepository.flush();
        resetTokenRepository.deleteAll();
        resetTokenRepository.flush();
        userRepository.deleteAll();
        userRepository.flush();
    }

    private void register(String name, String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    @Test
    void firstAccountIsProjectManagerAndNextOnesAreMembers() throws Exception {
        register("Marwa", "Marwa@Test.com", "Test1234!");
        register("Wiam", "wiam@test.com", "Test1234!");

        Jwt marwa = jwtDecoder.decode(login("marwa@test.com", "Test1234!"));
        assertThat(marwa.getSubject()).isEqualTo("marwa@test.com");
        assertThat(marwa.getClaimAsString("role")).isEqualTo("CHEF_PROJET");
        assertThat(marwa.getClaimAsString("name")).isEqualTo("Marwa");
        assertThat(marwa.getExpiresAt()).isNotNull();

        Jwt wiam = jwtDecoder.decode(login("wiam@test.com", "Test1234!"));
        assertThat(wiam.getClaimAsString("role")).isEqualTo("MEMBRE");
    }

    @Test
    void passwordIsStoredHashed() throws Exception {
        register("Marwa", "marwa@test.com", "Test1234!");
        User user = userRepository.findByEmailIgnoreCase("marwa@test.com").orElseThrow();
        assertThat(user.getPasswordHash()).isNotEqualTo("Test1234!").startsWith("$2");
    }

    @Test
    void registerWithExistingEmailReturns409() throws Exception {
        register("Marwa", "marwa@test.com", "Test1234!");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Autre\",\"email\":\"MARWA@test.com\",\"password\":\"Test1234!\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void registerWithInvalidDataReturns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Marwa\",\"email\":\"pas-un-email\",\"password\":\"court\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginWithWrongPasswordOrUnknownEmailReturns401() throws Exception {
        register("Marwa", "marwa@test.com", "Test1234!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"marwa@test.com\",\"password\":\"mauvais\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inconnu@test.com\",\"password\":\"Test1234!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiRequiresAValidToken() throws Exception {
        register("Marwa", "marwa@test.com", "Test1234!");
        String token = login("marwa@test.com", "Test1234!");

        mockMvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer faux.jeton.jwt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void healthEndpointsStayPublic() throws Exception {
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void disabledAccountCannotLoginAndItsTokenIsRejected() throws Exception {
        register("Marwa", "marwa@test.com", "Test1234!");
        register("Wiam", "wiam@test.com", "Test1234!");
        String token = login("wiam@test.com", "Test1234!");

        User wiam = userRepository.findByEmailIgnoreCase("wiam@test.com").orElseThrow();
        wiam.setActive(false);
        userRepository.save(wiam);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"wiam@test.com\",\"password\":\"Test1234!\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usersEndpointListsOnlyActiveAccounts() throws Exception {
        register("Marwa", "marwa@test.com", "Test1234!");
        register("Wiam", "wiam@test.com", "Test1234!");
        String token = login("marwa@test.com", "Test1234!");
        User wiam = userRepository.findByEmailIgnoreCase("wiam@test.com").orElseThrow();
        wiam.setActive(false);
        userRepository.save(wiam);

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Marwa"));
    }

    @Test
    void forgotAndResetPassword() throws Exception {
        register("Marwa", "marwa@test.com", "Test1234!");

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inconnu@test.com\"}"))
                .andExpect(status().isNoContent());
        assertThat(resetTokenRepository.count()).isZero();

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"marwa@test.com\"}"))
                .andExpect(status().isNoContent());
        List<PasswordResetToken> tokens = resetTokenRepository.findAll();
        assertThat(tokens).hasSize(1);
        String resetToken = tokens.get(0).getToken();

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + resetToken + "\",\"password\":\"Nouveau123!\"}"))
                .andExpect(status().isNoContent());
        login("marwa@test.com", "Nouveau123!");

        // le lien ne sert qu'une fois
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + resetToken + "\",\"password\":\"Encore123!\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutReturns204() throws Exception {
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }
}
