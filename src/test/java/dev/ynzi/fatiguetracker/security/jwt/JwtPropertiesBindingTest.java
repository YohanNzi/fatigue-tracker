package dev.ynzi.fatiguetracker.security.jwt;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Le binding Spring choisit bien le constructeur canonique (trois paramètres). */
class JwtPropertiesBindingTest {

    private static final String STRONG_SECRET = "c2VjcmV0LXRlc3QtZGUtMzItb2N0ZXRzLW1pbmltdW0tcG91ci1oczI1Ng==";

    @Test
    void bind_readsAllowDevSecretFlag() {
        JwtProperties properties = bind(Map.of(
                "security.jwt.secret", STRONG_SECRET,
                "security.jwt.expiration-minutes", "60",
                "security.jwt.allow-dev-secret", "false"));

        assertThat(properties.allowDevSecret()).isFalse();
        assertThat(properties.secret()).isEqualTo(STRONG_SECRET);
    }

    @Test
    void bind_withDevSecretOnProtectedEnvironment_fails() {
        assertThatThrownBy(() -> bind(Map.of(
                "security.jwt.secret", JwtProperties.DEV_ONLY_SECRET,
                "security.jwt.expiration-minutes", "60",
                "security.jwt.allow-dev-secret", "false")))
                .isInstanceOf(BindException.class)
                .hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void bind_withoutAllowFlag_refusesDevSecret() {
        // Fail-closed : un environnement qui n'a rien configuré ne doit pas signer avec le secret public.
        assertThatThrownBy(() -> bind(Map.of(
                "security.jwt.secret", JwtProperties.DEV_ONLY_SECRET,
                "security.jwt.expiration-minutes", "60")))
                .isInstanceOf(BindException.class)
                .hasRootCauseInstanceOf(IllegalStateException.class);
    }

    private static JwtProperties bind(Map<String, String> values) {
        return new Binder(new MapConfigurationPropertySource(values))
                .bind("security.jwt", JwtProperties.class)
                .get();
    }
}
