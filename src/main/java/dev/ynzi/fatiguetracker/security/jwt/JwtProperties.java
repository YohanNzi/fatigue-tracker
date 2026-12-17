package dev.ynzi.fatiguetracker.security.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * Paramètres du JWT stateless (J3, voir {@link JwtService} et application.yml).
 *
 * @param secret          clé de signature HS256, encodée base64 (au moins 256 bits une
 *                        fois décodée). <b>Fournie via la variable d'environnement
 *                        {@code JWT_SECRET} en dehors de dev</b> — la valeur par défaut
 *                        d'application.yml est explicitement marquée "dev only" et ne
 *                        doit jamais servir en production.
 * @param expirationMinutes durée de validité d'un token émis
 * @param allowDevSecret  false par défaut (fail-closed) : interdit de démarrer avec le secret
 *                        versionné ; true seulement en local et dans les tests
 */
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(String secret, long expirationMinutes, boolean allowDevSecret) {

    /**
     * Valeur par défaut versionnée dans application.yml, donc publique : quiconque la connaît
     * peut forger un jeton MAINT. Refusée dès que {@code allowDevSecret} vaut false (Render).
     */
    public static final String DEV_ONLY_SECRET = "DWDtOJsFba/vEviEk1XcCn2rMDNq3VBkE3RX4gMQSl/oGPcbt4KSCnnCn0qOQ9jm";

    public JwtProperties(String secret, long expirationMinutes) {
        this(secret, expirationMinutes, true);
    }

    @ConstructorBinding
    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("security.jwt.secret est requis");
        }
        if (!allowDevSecret && DEV_ONLY_SECRET.equals(secret)) {
            throw new IllegalStateException("security.jwt.secret vaut le secret de dev public : "
                    + "définir JWT_SECRET (security.jwt.allow-dev-secret=false sur cet environnement)");
        }
        if (expirationMinutes <= 0) {
            throw new IllegalArgumentException("security.jwt.expiration-minutes doit être strictement positif");
        }
    }
}
