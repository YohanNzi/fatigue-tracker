package dev.ynzi.fatiguetracker.reading.raw;

import dev.ynzi.fatiguetracker.common.ApiError;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consultation des relevés bruts archivés dans MongoDB (J5.5), paginés, du plus récent au
 * plus ancien. Lecture publique (comme le reste de l'API en lecture) ; l'archivage lui-même
 * se fait à l'ingestion d'un relevé (voir {@link dev.ynzi.fatiguetracker.reading.FlightReadingService}).
 */
@RestController
@RequestMapping("/api/aircraft/{aircraftId}/raw-readings")
@Tag(name = "Raw readings", description = "Relevés bruts archivés (MongoDB, persistance polyglotte)")
public class RawFlightReadingController {

    private static final Logger LOGGER = LoggerFactory.getLogger(RawFlightReadingController.class);

    private final RawFlightReadingRepository rawFlightReadingRepository;

    public RawFlightReadingController(RawFlightReadingRepository rawFlightReadingRepository) {
        this.rawFlightReadingRepository = rawFlightReadingRepository;
    }

    @GetMapping
    public PagedModel<RawFlightReadingResponse> list(
            @PathVariable Long aircraftId,
            @PageableDefault(size = 20, sort = "receivedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(
                rawFlightReadingRepository.findByAircraftId(aircraftId, pageable).map(RawFlightReadingResponse::from));
    }

    /** Le store brut est auxiliaire : son indisponibilité se dit (503) et se journalise. */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiError> handleStoreUnavailable(DataAccessException ex, HttpServletRequest request) {
        LOGGER.warn("Store brut (Mongo) indisponible", ex);
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(ApiError.of(
                status.value(),
                status.getReasonPhrase(),
                "Relevés bruts momentanément indisponibles",
                request.getRequestURI()));
    }
}
