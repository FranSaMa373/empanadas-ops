package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import com.sanmartin.empanadas_backend.shared.exception.ProblemDetailWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

/**
 * Rejects {@code POST /api/auth/login} with 429 while the client IP is blocked, before
 * BCrypt runs. The client IP is {@code getRemoteAddr()}: in prod Tomcat already replaced
 * it with the reverse proxy's X-Forwarded-For ({@code server.forward-headers-strategy}).
 * Not a bean on purpose, so it only runs inside the security chain.
 */
class FiltroLimiteLogin extends OncePerRequestFilter {

    private static final RequestMatcher LOGIN =
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/login");

    private final LimiteIntentosLogin limite;
    private final ProblemDetailWriter problems;

    FiltroLimiteLogin(LimiteIntentosLogin limite, ProblemDetailWriter problems) {
        this.limite = limite;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !LOGIN.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<Duration> bloqueo = limite.bloqueo(request.getRemoteAddr());
        if (bloqueo.isPresent()) {
            long segundos = Math.max(1, (bloqueo.get().toMillis() + 999) / 1000);
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(segundos));
            problems.write(response, HttpStatus.TOO_MANY_REQUESTS, "Demasiados intentos",
                    "Demasiados intentos fallidos de inicio de sesión. Esperá unos minutos y volvé a intentar.");
            return;
        }
        chain.doFilter(request, response);
    }
}
