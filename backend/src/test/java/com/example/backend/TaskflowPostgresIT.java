package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Test d'INTEGRATION sur un vrai PostgreSQL 16 (la meme image que docker compose),
 * demarre dans Docker par Testcontainers. Lance par Failsafe pendant "mvnw verify" (suffixe IT).
 * Pas de profil "test" ici : pas de H2, la vraie base et les vraies migrations Flyway.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=cle-de-test-uniquement-pour-les-tests-0123456789",
        "app.reminders.cron=-"
})
@AutoConfigureMockMvc
@Testcontainers
class TaskflowPostgresIT {

    private static final String MOT_DE_PASSE = "Test1234!";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void flywayAppliqueToutesLesMigrationsSurPostgres16() {
        assertThat(jdbc.queryForObject("SHOW server_version", String.class)).startsWith("16");
        assertThat(jdbc.queryForObject(
                "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank DESC LIMIT 1",
                String.class)).isEqualTo("9");
    }

    @Test
    void parcoursCompletAvecDeVraisJetonsJwt() throws Exception {
        inscrire("Marwa", "marwa@it.com"); // premier compte : chef de projet
        inscrire("Wiam", "wiam@it.com");
        String chef = connecter("marwa@it.com");
        String membre = connecter("wiam@it.com");
        Long wiamId = jdbc.queryForObject("SELECT id FROM users WHERE email = 'wiam@it.com'", Long.class);

        long tacheDeWiam = creerTache(chef, """
                {"title":"Préparer la DÉMO","priority":"HIGH","dueDate":"%s","assigneeId":%d}
                """.formatted(LocalDate.now().plusDays(1), wiamId));
        creerTache(chef, """
                {"title":"Relire le rapport","priority":"LOW"}
                """);

        // Un membre ne voit que les tâches qui lui sont assignées
        mockMvc.perform(get("/api/tasks").header(HttpHeaders.AUTHORIZATION, membre))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Préparer la DÉMO"));

        // Recherche insensible à la casse, y compris les majuscules accentuées (lower() de PostgreSQL)
        mockMvc.perform(get("/api/tasks").param("q", "démo").header(HttpHeaders.AUTHORIZATION, chef))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Le membre commente sa tâche
        mockMvc.perform(post("/api/tasks/{id}/comments", tacheDeWiam)
                        .header(HttpHeaders.AUTHORIZATION, membre)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Je m'en occupe\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Wiam"));

        // Le tableau de bord du chef compte les tâches de toute l'équipe
        mockMvc.perform(get("/api/stats").header(HttpHeaders.AUTHORIZATION, chef))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("TEAM"))
                .andExpect(jsonPath("$.total").value(2));

        // Sans jeton : refusé
        mockMvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
    }

    private void inscrire(String nom, String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s","password":"%s"}
                                """.formatted(nom, email, MOT_DE_PASSE)))
                .andExpect(status().isCreated());
    }

    /** @return l'en-tête Authorization prêt à l'emploi ("Bearer ..."). */
    private String connecter(String email) throws Exception {
        String reponse = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, MOT_DE_PASSE)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String jeton = JsonPath.read(reponse, "$.token");
        return "Bearer " + jeton;
    }

    private long creerTache(String autorisation, String json) throws Exception {
        String reponse = mockMvc.perform(post("/api/tasks")
                        .header(HttpHeaders.AUTHORIZATION, autorisation)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(reponse, "$.id");
        return id.longValue();
    }
}
