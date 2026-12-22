package dev.ynzi.fatiguetracker.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ynzi.fatiguetracker.common.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Clock;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Borne le volume que le compte MAINT public de la démo peut écrire entre deux remises à zéro :
 * taille du corps (413) et nombre d'écritures par compte et par minute (429). Sans ces bornes,
 * un visiteur pouvait remplir PostgreSQL ou MongoDB, ou saturer la mémoire du recalcul.
 * <p>
 * S'applique à toute méthode d'écriture, sans filtrer sur le chemin : une variante encodée de
 * l'URL ne contourne donc pas la limite. Le compteur suit les comptes authentifiés, en nombre
 * fini ; la connexion, anonyme, a son propre limiteur
 * ({@link dev.ynzi.fatiguetracker.security.auth.LoginRateLimiter}).
 */
public class WriteLimitFilter extends OncePerRequestFilter {

    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final ConcurrentHashMap<String, MinuteCount> writesByAccount = new ConcurrentHashMap<>();
    private final WriteLimitProperties properties;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    public WriteLimitFilter(WriteLimitProperties properties, Clock clock, ObjectMapper objectMapper) {
        this.properties = properties;
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return READ_METHODS.contains(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Principal account = request.getUserPrincipal();
        if (account != null && !tryAcquire(account.getName())) {
            response.setHeader(HttpHeaders.RETRY_AFTER, "60");
            reject(request, response, HttpStatus.TOO_MANY_REQUESTS, "Trop d'écritures en une minute, réessayez dans un instant");
            return;
        }

        int maxBytes = properties.maxBodyBytes();
        HttpServletRequest bounded = request;
        boolean tooLarge = request.getContentLengthLong() > maxBytes;
        if (request.getContentLengthLong() < 0) {
            // Taille non annoncée (Transfer-Encoding: chunked) : lire au plus un octet de trop.
            byte[] body = request.getInputStream().readNBytes(maxBytes + 1);
            tooLarge = body.length > maxBytes;
            bounded = new BufferedBodyRequest(request, body);
        }
        if (tooLarge) {
            reject(request, response, HttpStatus.PAYLOAD_TOO_LARGE,
                    "Corps de requête trop volumineux (maximum " + maxBytes + " octets)");
            return;
        }
        chain.doFilter(bounded, response);
    }

    private boolean tryAcquire(String account) {
        long minute = clock.millis() / 60_000;
        MinuteCount count = writesByAccount.merge(account, new MinuteCount(minute, 1),
                (current, first) -> current.minute() >= minute ? new MinuteCount(current.minute(), current.writes() + 1) : first);
        return count.writes() <= properties.maxWritesPerMinute();
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(),
                ApiError.of(status.value(), status.getReasonPhrase(), message, request.getRequestURI()));
    }

    private record MinuteCount(long minute, int writes) {
    }

    /** Rejoue un corps déjà lu en mémoire. */
    private static final class BufferedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        private BufferedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream source = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return source.read();
                }

                @Override
                public int read(byte[] buffer, int offset, int length) {
                    return source.read(buffer, offset, length);
                }

                @Override
                public boolean isFinished() {
                    return source.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("Lecture asynchrone non prise en charge");
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
