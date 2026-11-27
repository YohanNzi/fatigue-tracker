package dev.ynzi.fatiguetracker.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Remise à zéro automatique des données de démonstration (démo publique).
 * <p>
 * Les identifiants du compte MAINT sont publics (README, écran de connexion) : n'importe qui
 * peut modifier ou supprimer la flotte en ligne. Pour qu'une démo montrée en direct parte
 * toujours d'un état propre, la flotte est restaurée :
 * <ul>
 *   <li>au démarrage : sur l'offre gratuite Render, le service s'endort après ~15 min
 *       d'inactivité, donc le démarrage à froid précède en pratique chaque démonstration ;</li>
 *   <li>périodiquement tant que le service est éveillé ({@code app.demo.auto-reset.cron}).</li>
 * </ul>
 * Désactivé par défaut (dev local, tests) ; activé sur Render via
 * {@code DEMO_AUTO_RESET_ENABLED=true}.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.demo.auto-reset", name = "enabled", havingValue = "true")
public class DemoAutoReset {

    private static final Logger LOGGER = LoggerFactory.getLogger(DemoAutoReset.class);

    private final DemoResetService demoResetService;

    public DemoAutoReset(DemoResetService demoResetService) {
        this.demoResetService = demoResetService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void resetOnStartup() {
        resetSafely("démarrage");
    }

    @Scheduled(cron = "${app.demo.auto-reset.cron}")
    public void resetPeriodically() {
        resetSafely("planifiée");
    }

    private void resetSafely(String trigger) {
        try {
            int aircraft = demoResetService.reset();
            LOGGER.info("Remise à zéro de la démo ({}) : {} appareils restaurés", trigger, aircraft);
        } catch (Exception e) {
            // Un échec ne doit ni empêcher le démarrage ni interrompre les déclenchements suivants.
            LOGGER.error("Échec de la remise à zéro de la démo ({})", trigger, e);
        }
    }
}
