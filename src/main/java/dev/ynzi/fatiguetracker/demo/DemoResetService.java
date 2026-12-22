package dev.ynzi.fatiguetracker.demo;

import dev.ynzi.fatiguetracker.aircraft.AircraftRepository;
import dev.ynzi.fatiguetracker.fatigue.FatigueService;
import dev.ynzi.fatiguetracker.fatigue.batch.BatchHistoryCleaner;
import dev.ynzi.fatiguetracker.reading.FlightReadingRepository;
import dev.ynzi.fatiguetracker.reading.raw.RawFlightReading;
import dev.ynzi.fatiguetracker.reading.raw.RawFlightReadingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class DemoResetService {

    private static final String DEMO_SEED = "db/migration/V5__seed_demo_data.sql";

    private static final Logger LOGGER = LoggerFactory.getLogger(DemoResetService.class);

    private final AircraftRepository aircraftRepository;
    private final FlightReadingRepository flightReadingRepository;
    private final RawFlightReadingRepository rawFlightReadingRepository;
    private final FatigueService fatigueService;
    private final BatchHistoryCleaner batchHistoryCleaner;
    private final DataSource dataSource;
    private final TransactionTemplate transactionTemplate;

    public DemoResetService(AircraftRepository aircraftRepository,
                            FlightReadingRepository flightReadingRepository,
                            RawFlightReadingRepository rawFlightReadingRepository,
                            FatigueService fatigueService,
                            BatchHistoryCleaner batchHistoryCleaner,
                            DataSource dataSource,
                            PlatformTransactionManager transactionManager) {
        this.aircraftRepository = aircraftRepository;
        this.flightReadingRepository = flightReadingRepository;
        this.rawFlightReadingRepository = rawFlightReadingRepository;
        this.fatigueService = fatigueService;
        this.batchHistoryCleaner = batchHistoryCleaner;
        this.dataSource = dataSource;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * Restaure les données relationnelles de démonstration puis recalcule leur fatigue.
     * Le recalcul reste volontairement hors de la transaction du reset : Spring Batch
     * refuse de démarrer lorsqu'une transaction est déjà active sur le thread appelant.
     */
    public int reset() {
        transactionTemplate.executeWithoutResult(status -> wipeAndSeed());
        fatigueService.recompute();
        reseedRawReadings();
        purgeBatchHistory();
        return Math.toIntExact(aircraftRepository.count());
    }

    /**
     * Réaligne le store brut sur les nouveaux identifiants d'appareils. Best-effort, comme
     * l'archivage à l'ingestion : une panne Mongo ne fait pas échouer la remise à zéro.
     */
    private void reseedRawReadings() {
        try {
            rawFlightReadingRepository.deleteAll();
            Instant now = Instant.now();
            rawFlightReadingRepository.saveAll(flightReadingRepository.findAllWithAircraft().stream()
                    .map(reading -> new RawFlightReading(
                            reading.getAircraft().getId(),
                            reading.getRecordedAt(),
                            reading.getCycles(),
                            reading.getMaxLoadFactor(),
                            reading.getFlightHours(),
                            now,
                            "demo-seed",
                            Map.of("registration", reading.getAircraft().getRegistration())))
                    .toList());
        } catch (RuntimeException e) {
            LOGGER.warn("Réalimentation des relevés bruts (Mongo) échouée", e);
        }
    }

    /**
     * Garde les 5 dernières minutes : la liste des exécutions à purger reste ainsi figée même si
     * un autre recalcul se termine pendant la purge. Un échec ne fait pas échouer la remise à zéro.
     */
    private void purgeBatchHistory() {
        try {
            batchHistoryCleaner.deleteFinishedBefore(LocalDateTime.now().minusMinutes(5));
        } catch (RuntimeException e) {
            LOGGER.warn("Purge de l'historique Spring Batch échouée", e);
        }
    }

    /** Supprime la flotte entière et rejoue l'unique source SQL du seed de démonstration. */
    @Transactional
    void wipeAndSeed() {
        aircraftRepository.deleteAllInBatch();
        new ResourceDatabasePopulator(new ClassPathResource(DEMO_SEED)).execute(dataSource);
    }
}
