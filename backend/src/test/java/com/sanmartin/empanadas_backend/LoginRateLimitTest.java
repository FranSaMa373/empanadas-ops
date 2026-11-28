package com.sanmartin.empanadas_backend;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Login rate limit (S2): 5 failed attempts per client IP within 15 minutes, then 429.
 * Every test uses its own IP because the limiter lives in the shared Spring context.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoginRateLimitTest {

    private static final String EMAIL = "duenio@ratelimit.test";
    private static final String PASSWORD = "secreta123";

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        usuarios.deleteAll();
        Usuario duenio = new Usuario();
        duenio.setNombre("Dueño");
        duenio.setEmail(EMAIL);
        duenio.setPasswordHash(passwordEncoder.encode(PASSWORD));
        duenio.setRol(Rol.DUENIO);
        usuarios.save(duenio);
    }

    /**
     * Real double-submit CSRF. SecurityMockMvc's csrf() swaps the shared CSRF repository of the
     * cached context, so later classes sharing it stop getting the XSRF-TOKEN cookie.
     */
    private RequestPostProcessor csrf() {
        return request -> {
            try {
                jakarta.servlet.http.Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse()
                        .getCookie("XSRF-TOKEN");
                assertThat(xsrf).as("XSRF-TOKEN cookie").isNotNull();
                request.setCookies(xsrf);
                request.addHeader("X-XSRF-TOKEN", xsrf.getValue());
                return request;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }

    private static RequestPostProcessor desde(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private ResultActions login(String ip, String password) throws Exception {
        return login(ip, EMAIL, password);
    }

    private ResultActions login(String ip, String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .with(csrf())
                .with(desde(ip))
                .param("email", email)
                .param("password", password));
    }

    private void fallar(String ip, int veces) throws Exception {
        for (int i = 0; i < veces; i++) {
            login(ip, "incorrecta").andExpect(status().isUnauthorized());
        }
    }

    @Test
    void tras_5_intentos_fallidos_responde_429_con_problem_detail_y_retry_after() throws Exception {
        String ip = "198.51.100.1";
        fallar(ip, 5);

        // Even the right password is rejected while the IP is blocked, and no session is created.
        String retryAfter = login(ip, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.title").value("Demasiados intentos"))
                .andExpect(jsonPath("$.detail").value(
                        "Demasiados intentos fallidos de inicio de sesión. Esperá unos minutos y volvé a intentar."))
                .andExpect(header().exists("Retry-After"))
                .andExpect(cookie().doesNotExist("SESSION"))
                .andReturn().getResponse().getHeader("Retry-After");

        assertThat(Long.parseLong(retryAfter)).isBetween(1L, 15L * 60);

        // The block did not log anyone in.
        mvc.perform(get("/api/me").with(desde(ip))).andExpect(status().isUnauthorized());
    }

    @Test
    void el_bloqueo_es_por_ip() throws Exception {
        fallar("198.51.100.2", 5);
        login("198.51.100.2", PASSWORD).andExpect(status().isTooManyRequests());

        login("198.51.100.3", PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void un_login_exitoso_no_reinicia_el_contador() throws Exception {
        String ip = "198.51.100.4";
        fallar(ip, 4);
        login(ip, PASSWORD).andExpect(status().isNoContent());

        // A valid account (e.g. an employee's) must not buy more guesses: failures only
        // expire with the window, so the fifth failure blocks the IP.
        fallar(ip, 1);
        login(ip, PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void el_limite_cuenta_por_ip_aunque_cambie_el_email() throws Exception {
        String ip = "198.51.100.6";
        for (int i = 1; i <= 5; i++) {
            login(ip, "otro" + i + "@ratelimit.test", "incorrecta").andExpect(status().isUnauthorized());
        }
        login(ip, PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void cuatro_fallos_todavia_permiten_entrar() throws Exception {
        String ip = "198.51.100.5";
        fallar(ip, 4);
        login(ip, PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void las_respuestas_de_api_llevan_cache_control_no_store() throws Exception {
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }
}
