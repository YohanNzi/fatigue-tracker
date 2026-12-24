package dev.ynzi.fatiguetracker.security.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginRateLimiterTest {

    private static final String IP = "203.0.113.7";

    private MutableClock clock;
    private LoginRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-08-19T10:00:00Z"));
        rateLimiter = new LoginRateLimiter(new LoginRateLimitProperties(3, 15), clock);
    }

    @Test
    void checkNotBlocked_afterMaxAttemptsFailures_blocksLogin() {
        recordFailures(3);

        assertThatThrownBy(() -> rateLimiter.checkNotBlocked(IP, "demo.maint"))
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void checkNotBlocked_afterWindowExpiration_unblocksLogin() {
        recordFailures(3);
        clock.advance(Duration.ofMinutes(15));

        assertThatNoException().isThrownBy(() -> rateLimiter.checkNotBlocked(IP, "demo.maint"));
    }

    @Test
    void recordSuccess_resetsFailures() {
        recordFailures(3);
        rateLimiter.recordSuccess(IP, "demo.maint");

        assertThatNoException().isThrownBy(() -> rateLimiter.checkNotBlocked(IP, "demo.maint"));
    }

    @Test
    void checkNotBlocked_failuresFromAnotherIp_doNotLockTheAccount() {
        recordFailures(3);

        assertThatNoException().isThrownBy(() -> rateLimiter.checkNotBlocked("198.51.100.42", "demo.maint"));
    }

    @Test
    void checkNotBlocked_failuresFromEverChangingIps_hitGlobalCap() {
        for (int i = 0; i < 3 * LoginRateLimiter.GLOBAL_ATTEMPTS_FACTOR; i++) {
            rateLimiter.recordFailure("10.0.0." + i, "demo.maint");
        }

        assertThatThrownBy(() -> rateLimiter.checkNotBlocked("10.0.1.1", "demo.maint"))
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void checkNotBlocked_belowGlobalCap_otherIpsStillAllowed() {
        for (int i = 0; i < 3 * LoginRateLimiter.GLOBAL_ATTEMPTS_FACTOR - 1; i++) {
            rateLimiter.recordFailure("10.0.0." + i, "demo.maint");
        }

        assertThatNoException().isThrownBy(() -> rateLimiter.checkNotBlocked("10.0.1.1", "demo.maint"));
    }

    @Test
    void recordFailure_withManyRandomUsernames_keepsMemoryBounded() {
        for (int i = 0; i < LoginRateLimiter.MAX_TRACKED_KEYS + 500; i++) {
            rateLimiter.recordFailure(IP, "random-" + i);
        }

        assertThat(rateLimiter.trackedKeys()).isLessThanOrEqualTo(LoginRateLimiter.MAX_TRACKED_KEYS);
    }

    @Test
    void recordFailure_floodOfRandomUsernames_doesNotEraseTheGlobalCapOfATargetedAccount() {
        for (int i = 0; i < 3 * LoginRateLimiter.GLOBAL_ATTEMPTS_FACTOR; i++) {
            rateLimiter.recordFailure("10.0.0." + i, "demo.maint");
        }

        for (int i = 0; i < 3 * LoginRateLimiter.MAX_TRACKED_KEYS; i++) {
            rateLimiter.recordFailure(IP, "random-" + i);
        }

        assertThatThrownBy(() -> rateLimiter.checkNotBlocked("10.0.1.1", "demo.maint"))
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }

    private void recordFailures(int count) {
        for (int attempt = 0; attempt < count; attempt++) {
            rateLimiter.recordFailure(IP, "demo.maint");
        }
    }

    /** Horloge fondée sur un instant fixe, avançable explicitement par les tests. */
    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
