package dev.ynzi.fatiguetracker.reading.raw;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class RawFlightReadingControllerTest {

    @Test
    void unavailableStore_returns503() throws Exception {
        RawFlightReadingRepository repository = mock(RawFlightReadingRepository.class);
        when(repository.findByAircraftId(eq(1L), any()))
                .thenThrow(new DataAccessResourceFailureException("mongo injoignable"));

        standaloneSetup(new RawFlightReadingController(repository))
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build()
                .perform(get("/api/aircraft/1/raw-readings"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Relevés bruts momentanément indisponibles"));
    }
}
