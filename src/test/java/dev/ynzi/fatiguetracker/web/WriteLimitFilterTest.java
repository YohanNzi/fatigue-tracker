package dev.ynzi.fatiguetracker.web;

import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WriteLimitFilterTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final WriteLimitFilter filter = new WriteLimitFilter(new WriteLimitProperties(10, 2), clock,
            JsonMapper.builder().findAndAddModules().build());

    WriteLimitFilterTest() {
        when(clock.millis()).thenReturn(NOW.toEpochMilli());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @Test
    void bodyAtTheLimit_passes_andOneByteMore_returns413() throws Exception {
        assertThat(send(write("a", "0123456789")).getStatus()).isEqualTo(200);

        MockHttpServletResponse rejected = send(write("a", "0123456789X"));
        assertThat(rejected.getStatus()).isEqualTo(413);
        assertThat(rejected.getContentAsString()).contains("\"status\":413");
    }

    @Test
    void chunkedBody_isMeasuredThenReplayedIntact() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(chunked("0123456789"), new MockHttpServletResponse(), chain);
        assertThat(chain.getRequest().getInputStream().readAllBytes())
                .isEqualTo("0123456789".getBytes(StandardCharsets.UTF_8));

        assertThat(send(chunked("0123456789X")).getStatus()).isEqualTo(413);
    }

    @Test
    void writesAreCountedPerAccountAndPerMinute() throws Exception {
        assertThat(send(write("maint", "")).getStatus()).isEqualTo(200);
        assertThat(send(write("maint", "")).getStatus()).isEqualTo(200);

        MockHttpServletResponse rejected = send(write("maint", ""));
        assertThat(rejected.getStatus()).isEqualTo(429);
        assertThat(rejected.getHeader("Retry-After")).isEqualTo("60");
        assertThat(send(write("autre", "")).getStatus()).isEqualTo(200);

        when(clock.millis()).thenReturn(NOW.plusSeconds(60).toEpochMilli());
        assertThat(send(write("maint", "")).getStatus()).isEqualTo(200);
    }

    @Test
    void readsAreNeverLimited() throws Exception {
        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest read = write("maint", "");
            read.setMethod("GET");
            assertThat(send(read).getStatus()).isEqualTo(200);
        }
    }

    private MockHttpServletResponse send(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private static MockHttpServletRequest write(String account, String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/aircraft");
        fill(request, account, body);
        return request;
    }

    /** Transfer-Encoding: chunked : le conteneur ne connaît pas la taille à l'avance. */
    private static MockHttpServletRequest chunked(String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/aircraft") {
            @Override
            public long getContentLengthLong() {
                return -1;
            }
        };
        fill(request, "chunked", body);
        return request;
    }

    private static void fill(MockHttpServletRequest request, String account, String body) {
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        request.setUserPrincipal(() -> account);
    }
}
