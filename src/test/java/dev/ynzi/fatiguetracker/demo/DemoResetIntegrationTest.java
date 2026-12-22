package dev.ynzi.fatiguetracker.demo;

import dev.ynzi.fatiguetracker.AbstractIntegrationTest;
import dev.ynzi.fatiguetracker.aircraft.Aircraft;
import dev.ynzi.fatiguetracker.aircraft.AircraftRepository;
import dev.ynzi.fatiguetracker.fatigue.FatigueService;
import dev.ynzi.fatiguetracker.fatigue.FatigueStatusRepository;
import dev.ynzi.fatiguetracker.reading.raw.RawFlightReading;
import dev.ynzi.fatiguetracker.reading.raw.RawFlightReadingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Test bout en bout du reset contre Postgres et le vrai job Spring Batch. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DemoResetIntegrationTest extends AbstractIntegrationTest {

    private static final Set<String> DEMO_REGISTRATIONS =
            Set.of("F-GKXA", "F-GKXB", "F-GKXC", "F-GKXD", "F-GKXE");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AircraftRepository aircraftRepository;

    @Autowired
    private FatigueStatusRepository fatigueStatusRepository;

    @Autowired
    private RawFlightReadingRepository rawFlightReadingRepository;

    @Autowired
    private FatigueService fatigueService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @WithMockUser(roles = "MAINT")
    void reset_restoresExactlyTheDemoFleetAndRecomputesFatigue() throws Exception {
        aircraftRepository.saveAndFlush(new Aircraft("F-EXTRA", "Avion hors démonstration", 10.0));

        mockMvc.perform(post("/api/demo/reset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aircraftSeeded").value(5));

        Set<String> registrations = aircraftRepository.findAll().stream()
                .map(Aircraft::getRegistration)
                .collect(Collectors.toSet());

        assertThat(aircraftRepository.count()).isEqualTo(5);
        assertThat(registrations).isEqualTo(DEMO_REGISTRATIONS);
        assertThat(fatigueStatusRepository.findAll())
                .hasSize(5)
                .anyMatch(status -> status.isMaintenanceAlert());

        Set<Long> aircraftIds = aircraftRepository.findAll().stream()
                .map(Aircraft::getId)
                .collect(Collectors.toSet());
        assertThat(rawFlightReadingRepository.findAll())
                .hasSize(15)
                .extracting(RawFlightReading::getAircraftId)
                .containsOnly(aircraftIds.toArray(Long[]::new));
    }

    @Test
    @WithMockUser(roles = "MAINT")
    void reset_purgesOldBatchHistoryButKeepsRecentAndRunningExecutions() throws Exception {
        long old = fatigueService.recompute().getId();
        long running = fatigueService.recompute().getId();
        long recent = fatigueService.recompute().getId();
        jdbcTemplate.update("UPDATE batch_job_execution SET end_time = end_time - INTERVAL '1 hour' WHERE job_execution_id = ?", old);
        jdbcTemplate.update("UPDATE batch_job_execution SET end_time = NULL WHERE job_execution_id = ?", running);

        mockMvc.perform(post("/api/demo/reset")).andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForList("SELECT job_execution_id FROM batch_job_execution", Long.class))
                .contains(running, recent)
                .doesNotContain(old);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM batch_job_instance", Long.class))
                .isEqualTo(jdbcTemplate.queryForObject("SELECT count(*) FROM batch_job_execution", Long.class));
    }
}
