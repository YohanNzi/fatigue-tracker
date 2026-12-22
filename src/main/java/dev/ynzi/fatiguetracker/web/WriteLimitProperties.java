package dev.ynzi.fatiguetracker.web;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bornes des écritures de l'API : le compte MAINT de la démo est public.
 *
 * @param maxBodyBytes       taille maximale du corps d'une requête, en octets
 * @param maxWritesPerMinute nombre maximal d'écritures par compte et par minute
 */
@ConfigurationProperties(prefix = "app.write-limits")
public record WriteLimitProperties(int maxBodyBytes, int maxWritesPerMinute) {

    public WriteLimitProperties {
        if (maxBodyBytes <= 0) {
            throw new IllegalArgumentException("app.write-limits.max-body-bytes doit être strictement positif");
        }
        if (maxWritesPerMinute <= 0) {
            throw new IllegalArgumentException("app.write-limits.max-writes-per-minute doit être strictement positif");
        }
    }
}
