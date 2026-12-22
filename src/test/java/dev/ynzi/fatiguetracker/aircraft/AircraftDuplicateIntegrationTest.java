package dev.ynzi.fatiguetracker.aircraft;

import dev.ynzi.fatiguetracker.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** L'unicité de l'immatriculation est portée par Postgres : elle se teste contre la vraie base. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "MAINT")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AircraftDuplicateIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AircraftRepository aircraftRepository;

    private Aircraft other;

    @BeforeEach
    void setUp() {
        aircraftRepository.saveAndFlush(new Aircraft("F-DUP1", "Rafale", 500.0));
        other = aircraftRepository.saveAndFlush(new Aircraft("F-DUP2", "Rafale", 500.0));
    }

    @Test
    void create_withExistingRegistration_returns409() throws Exception {
        mockMvc.perform(post("/api/aircraft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("F-DUP1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("L'immatriculation F-DUP1 est déjà utilisée par un autre appareil"));
    }

    @Test
    void update_withRegistrationOfAnotherAircraft_returns409() throws Exception {
        mockMvc.perform(put("/api/aircraft/{id}", other.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("F-DUP1")))
                .andExpect(status().isConflict());
    }

    @Test
    void update_keepingItsOwnRegistration_returns200() throws Exception {
        mockMvc.perform(put("/api/aircraft/{id}", other.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("F-DUP2")))
                .andExpect(status().isOk());
    }

    private static String body(String registration) {
        return """
                {"registration": "%s", "model": "Mirage 2000", "flightHours": 10.0}
                """.formatted(registration);
    }
}
