package dev.ynzi.fatiguetracker.demo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DemoAutoResetTest {

    @Test
    void resetOnStartup_and_periodically_restoreTheDemo() {
        DemoResetService service = mock(DemoResetService.class);
        DemoAutoReset autoReset = new DemoAutoReset(service);

        autoReset.resetOnStartup();
        autoReset.resetPeriodically();

        verify(service, times(2)).reset();
    }

    @Test
    void reset_failure_neverPropagates() {
        DemoResetService service = mock(DemoResetService.class);
        when(service.reset()).thenThrow(new IllegalStateException("base indisponible"));
        DemoAutoReset autoReset = new DemoAutoReset(service);

        assertThatNoException().isThrownBy(autoReset::resetOnStartup);
        assertThatNoException().isThrownBy(autoReset::resetPeriodically);
    }
}
