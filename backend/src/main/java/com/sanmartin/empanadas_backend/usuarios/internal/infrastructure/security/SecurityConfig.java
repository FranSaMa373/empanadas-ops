package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import com.sanmartin.empanadas_backend.shared.exception.ProblemDetailWriter;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final ProblemDetailWriter problems;
    private final LimiteIntentosLogin limiteLogin;
    private final UsuarioRepository usuarios;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/error").permitAll()
                        .requestMatchers("/actuator/**").denyAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/auth/csrf", "/api/auth/login").permitAll()
                        .requestMatchers("/api/usuarios/**").hasRole("DUENIO")
                        .requestMatchers("/api/insumos/**", "/api/compras/**", "/api/productos/**", "/api/stock/**",
                                "/api/catalogo/**", "/api/finanzas/**")
                        .hasRole("DUENIO")
                        // Orders are for staff too (D5), except opening hours and the cash close.
                        .requestMatchers("/api/pedidos/configuracion", "/api/pedidos/cierre").hasRole("DUENIO")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .formLogin(form -> form
                        .loginProcessingUrl("/api/auth/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        // A success does not reset the IP's failures (they expire with the window).
                        .successHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value()))
                        .failureHandler((request, response, exception) -> {
                            limiteLogin.registrarFallo(request.getRemoteAddr());
                            problems.write(response, HttpStatus.UNAUTHORIZED,
                                    "No autorizado", "Credenciales inválidas");
                        }))
                // BCrypt is expensive and the login is public: 5 failures per IP (IPv6: per /64) every 15 minutes.
                .addFilterBefore(new FiltroLimiteLogin(limiteLogin, problems),
                        UsernamePasswordAuthenticationFilter.class)
                // A session of a user that was deactivated or got another role is 401, even if closing it failed.
                .addFilterBefore(new FiltroSesionVigente(usuarios, problems), AuthorizationFilter.class)
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value()))
                        .invalidateHttpSession(true)
                        .deleteCookies("SESSION", "JSESSIONID"))
                .exceptionHandling(ex -> ex
                        .defaultAuthenticationEntryPointFor(
                                (request, response, exception) -> problems.write(response,
                                        HttpStatus.UNAUTHORIZED, "No autorizado", "Necesitás iniciar sesión"),
                                PathPatternRequestMatcher.pathPattern("/api/**"))
                        .accessDeniedHandler((request, response, exception) -> problems.write(response,
                                HttpStatus.FORBIDDEN, "Prohibido", "No tenés permiso para esta operación")))
                // Explicit: API responses (sessions, prices, salaries) must never be cached.
                .headers(headers -> headers.cacheControl(Customizer.withDefaults()))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                // La SPA no usa el login por redirect de formulario, así que guardar
                // la request original no aporta nada: solo hacía que cada 401 anónimo
                // creara una fila en spring_session.
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}