package dev.ynzi.fatiguetracker.security.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limiteur en mémoire des échecs de connexion, isolé par couple (adresse IP du client, nom
 * d'utilisateur).
 * <p>
 * La clé inclut l'IP : avec un nom d'utilisateur seul, n'importe qui pouvait bloquer un compte
 * de démo public pour tout le monde en 5 essais. Le nombre de clés suivies est borné
 * ({@link #MAX_TRACKED_KEYS}) : des noms d'utilisateur aléatoires ne peuvent plus faire grossir
 * la mémoire sans limite sur une petite instance.
 * <p>
 * Plafond global par identifiant ({@link #GLOBAL_ATTEMPTS_FACTOR} × la limite par IP) : derrière
 * Render + Cloudflare, l'IP vue par l'application peut être celle d'un nœud du proxy et changer
 * d'une requête à l'autre. Ce plafond borne la force brute sur un compte quelle que soit la
 * fiabilité de l'IP, tout en rendant le blocage malveillant d'un compte bien plus coûteux.
 */
@Component
public class LoginRateLimiter {

    static final int MAX_TRACKED_KEYS = 10_000;
    static final int GLOBAL_ATTEMPTS_FACTOR = 10;
    private static final String ANY_IP = "*";
    /** Après éviction, on redescend à 90 % : le parcours complet de la table reste rare. */
    private static final int EVICTION_TARGET = MAX_TRACKED_KEYS * 9 / 10;

    private final ConcurrentHashMap<String, ArrayDeque<Instant>> failuresByKey = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final int maxGlobalAttempts;
    private final Duration window;
    private final Clock clock;

    public LoginRateLimiter(LoginRateLimitProperties properties, Clock clock) {
        this.maxAttempts = properties.maxAttempts();
        this.maxGlobalAttempts = properties.maxAttempts() * GLOBAL_ATTEMPTS_FACTOR;
        this.window = Duration.ofMinutes(properties.windowMinutes());
        this.clock = clock;
    }

    public void checkNotBlocked(String clientIp, String username) {
        checkKey(key(clientIp, username), maxAttempts, username);
        checkKey(key(ANY_IP, username), maxGlobalAttempts, username);
    }

    private void checkKey(String key, int limit, String username) {
        failuresByKey.computeIfPresent(key, (ignored, failures) -> {
            removeExpired(failures);
            if (failures.isEmpty()) {
                return null;
            }
            if (failures.size() >= limit) {
                throw new TooManyLoginAttemptsException(username);
            }
            return failures;
        });
    }

    public void recordFailure(String clientIp, String username) {
        recordKey(key(clientIp, username));
        recordKey(key(ANY_IP, username));
    }

    private void recordKey(String key) {
        if (!failuresByKey.containsKey(key) && failuresByKey.size() >= MAX_TRACKED_KEYS) {
            makeRoom();
        }
        failuresByKey.compute(key, (ignored, failures) -> {
            ArrayDeque<Instant> currentFailures = failures != null ? failures : new ArrayDeque<>();
            removeExpired(currentFailures);
            currentFailures.addLast(clock.instant());
            return currentFailures;
        });
    }

    /** Un succès efface le compteur de cette IP ; le plafond global expire seul, avec sa fenêtre. */
    public void recordSuccess(String clientIp, String username) {
        failuresByKey.remove(key(clientIp, username));
    }

    int trackedKeys() {
        return failuresByKey.size();
    }

    /**
     * Purge les fenêtres expirées ; si la table reste trop pleine, évince les entrées qui ont le
     * moins d'échecs. Un flot de noms aléatoires (un échec chacun) s'évince donc lui-même avant
     * les comptes qui ont déjà accumulé des échecs.
     */
    private void makeRoom() {
        failuresByKey.forEach((key, failures) -> failuresByKey.computeIfPresent(key, (k, f) -> {
            removeExpired(f);
            return f.isEmpty() ? null : f;
        }));
        int excess = failuresByKey.size() - EVICTION_TARGET;
        if (excess <= 0) {
            return;
        }
        // Tailles copiées avant le tri : elles peuvent changer pendant qu'on trie.
        Map<String, Integer> failureCounts = new HashMap<>();
        failuresByKey.forEach((key, failures) -> failuresByKey.computeIfPresent(key, (k, f) -> {
            failureCounts.put(k, f.size());
            return f;
        }));
        failureCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .limit(excess)
                .forEach(entry -> failuresByKey.remove(entry.getKey()));
    }

    private static String key(String clientIp, String username) {
        return clientIp + '\u0000' + username;
    }

    private void removeExpired(ArrayDeque<Instant> failures) {
        Instant threshold = clock.instant().minus(window);
        while (!failures.isEmpty() && !failures.getFirst().isAfter(threshold)) {
            failures.removeFirst();
        }
    }
}
