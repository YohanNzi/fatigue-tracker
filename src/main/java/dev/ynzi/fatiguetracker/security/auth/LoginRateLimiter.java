package dev.ynzi.fatiguetracker.security.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limiteur en mémoire des échecs de connexion, isolé par couple (adresse IP du client, nom
 * d'utilisateur).
 * <p>
 * La clé inclut l'IP : avec un nom d'utilisateur seul, n'importe qui pouvait bloquer un compte
 * de démo public pour tout le monde en 5 essais. Le nombre de clés suivies est borné
 * ({@link #MAX_TRACKED_KEYS}) : des noms d'utilisateur aléatoires ne peuvent plus faire grossir
 * la mémoire sans limite sur une petite instance.
 */
@Component
public class LoginRateLimiter {

    static final int MAX_TRACKED_KEYS = 10_000;
    /** Après éviction, on redescend à 90 % : le parcours complet de la table reste rare. */
    private static final int EVICTION_TARGET = MAX_TRACKED_KEYS * 9 / 10;

    private final ConcurrentHashMap<String, ArrayDeque<Instant>> failuresByKey = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final Duration window;
    private final Clock clock;

    public LoginRateLimiter(LoginRateLimitProperties properties, Clock clock) {
        this.maxAttempts = properties.maxAttempts();
        this.window = Duration.ofMinutes(properties.windowMinutes());
        this.clock = clock;
    }

    public void checkNotBlocked(String clientIp, String username) {
        failuresByKey.computeIfPresent(key(clientIp, username), (ignored, failures) -> {
            removeExpired(failures);
            if (failures.isEmpty()) {
                return null;
            }
            if (failures.size() >= maxAttempts) {
                throw new TooManyLoginAttemptsException(username);
            }
            return failures;
        });
    }

    public void recordFailure(String clientIp, String username) {
        String key = key(clientIp, username);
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

    public void recordSuccess(String clientIp, String username) {
        failuresByKey.remove(key(clientIp, username));
    }

    int trackedKeys() {
        return failuresByKey.size();
    }

    /** Purge les fenêtres expirées ; si la table reste trop pleine, évince des entrées arbitraires. */
    private void makeRoom() {
        failuresByKey.forEach((key, failures) -> failuresByKey.computeIfPresent(key, (k, f) -> {
            removeExpired(f);
            return f.isEmpty() ? null : f;
        }));
        Iterator<String> keys = failuresByKey.keySet().iterator();
        while (failuresByKey.size() > EVICTION_TARGET && keys.hasNext()) {
            keys.next();
            keys.remove();
        }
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
