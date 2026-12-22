package dev.ynzi.fatiguetracker.fatigue.batch;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Purge l'historique Spring Batch. Chaque recalcul ajoute des lignes aux tables
 * {@code BATCH_*}, que le framework ne supprime jamais : sur la démo publique, des recalculs en
 * boucle rempliraient la base.
 */
@Component
public class BatchHistoryCleaner {

    private static final String OLD_EXECUTIONS =
            "(SELECT job_execution_id FROM batch_job_execution WHERE end_time < ?)";

    /** Ordre imposé par les clés étrangères : les enfants d'abord. */
    private static final List<String> DELETES = List.of(
            "DELETE FROM batch_step_execution_context WHERE step_execution_id IN "
                    + "(SELECT step_execution_id FROM batch_step_execution WHERE job_execution_id IN " + OLD_EXECUTIONS + ")",
            "DELETE FROM batch_step_execution WHERE job_execution_id IN " + OLD_EXECUTIONS,
            "DELETE FROM batch_job_execution_context WHERE job_execution_id IN " + OLD_EXECUTIONS,
            "DELETE FROM batch_job_execution_params WHERE job_execution_id IN " + OLD_EXECUTIONS,
            "DELETE FROM batch_job_execution WHERE end_time < ?");

    private final JdbcTemplate jdbcTemplate;

    public BatchHistoryCleaner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Une exécution en cours n'a pas de date de fin : elle n'est jamais touchée. */
    @Transactional
    public void deleteFinishedBefore(LocalDateTime cutoff) {
        DELETES.forEach(sql -> jdbcTemplate.update(sql, cutoff));
        jdbcTemplate.update("DELETE FROM batch_job_instance i WHERE NOT EXISTS "
                + "(SELECT 1 FROM batch_job_execution e WHERE e.job_instance_id = i.job_instance_id)");
    }
}
