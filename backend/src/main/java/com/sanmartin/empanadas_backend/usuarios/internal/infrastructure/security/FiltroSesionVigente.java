package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import com.sanmartin.empanadas_backend.shared.exception.ProblemDetailWriter;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every {@code /api/**} request authenticated by a session cookie re-reads its user (one query by email): a session whose user no
 * longer exists, is inactive or has another role than the one the session holds is invalidated and answered
 * 401. So revoking access (§6.3.7) does not depend only on the after-commit deletion of the sessions
 * ({@code CierreSesiones}): if that failed, the next request still stops here. Not a bean on purpose, so it
 * only runs inside the security chain (before authorization).
 */
@Slf4j
class FiltroSesionVigente extends OncePerRequestFilter {

    private static final RequestMatcher API = PathPatternRequestMatcher.pathPattern("/api/**");

    private final UsuarioRepository usuarios;
    private final ProblemDetailWriter problems;

    FiltroSesionVigente(UsuarioRepository usuarios, ProblemDetailWriter problems) {
        this.usuarios = usuarios;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !API.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        // Only a login held by a session cookie: the app's only kind (form login, no basic or remember-me).
        if (request.getRequestedSessionId() == null || auth == null || !auth.isAuthenticated()
                || auth instanceof AnonymousAuthenticationToken || vigente(auth)) {
            chain.doFilter(request, response);
            return;
        }
        SecurityContextHolder.clearContext();
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            try {
                sesion.invalidate();
            } catch (RuntimeException e) {
                // Still a 401: the next request re-checks and tries again.
                log.warn("Could not invalidate a revoked session", e);
            }
        }
        problems.write(response, HttpStatus.UNAUTHORIZED, "No autorizado", "Necesitás iniciar sesión");
    }

    /**
     * The user exists, is active and still has exactly the role the session holds. Only {@code ROLE_*}
     * authorities count (Spring Security also adds factor ones, like {@code FACTOR_PASSWORD}).
     */
    private boolean vigente(Authentication auth) {
        Optional<Usuario> usuario = usuarios.findByEmail(auth.getName());
        if (usuario.isEmpty() || !usuario.get().isActivo()) {
            return false;
        }
        Set<String> roles = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a != null && a.startsWith("ROLE_"))
                .collect(Collectors.toSet());
        return roles.equals(Set.of("ROLE_" + usuario.get().getRol().name()));
    }
}
