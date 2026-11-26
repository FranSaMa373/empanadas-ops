package com.sanmartin.empanadas_backend;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The {@code prod} profile (S2): Secure cookie, no Swagger, actuator limited to health,
 * no-store on the API and client IP taken from the reverse proxy's X-Forwarded-For.
 * Runs on a real port so Tomcat's forwarded-header handling is exercised too. No
 * spring-security-test post-processors here: {@code csrf()} swaps the shared CsrfFilter's
 * repository for a session-based one, which would break the real-HTTP requests.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Import(TestcontainersConfiguration.class)
class PerfilProdTest {

    private static final String EMAIL = "duenio@prod.test";
    private static final String PASSWORD = "secreta123";

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwordEncoder;
    @LocalServerPort int port;

    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).build();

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

    private Cookie csrfCookie() throws Exception {
        Cookie csrf = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(csrf).as("cookie XSRF-TOKEN").isNotNull();
        return csrf;
    }

    private Cookie login() throws Exception {
        Cookie csrf = csrfCookie();
        Cookie sesion = mvc.perform(post("/api/auth/login")
                        .cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue())
                        .param("email", EMAIL)
                        .param("password", PASSWORD))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("SESSION");
        assertThat(sesion).as("cookie SESSION").isNotNull();
        return sesion;
    }

    @Test
    void swagger_y_api_docs_no_existen() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isNotFound());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound());
        mvc.perform(get("/webjars/swagger-ui/index.html")).andExpect(status().isNotFound());
    }

    @Test
    void actuator_health_responde_sin_detalles() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void otros_endpoints_de_actuator_no_son_accesibles() throws Exception {
        Cookie sesion = login();
        for (String ruta : new String[] {"/actuator", "/actuator/info", "/actuator/env", "/actuator/beans",
                "/actuator/modulith", "/actuator/health/db"}) {
            // Not even for the owner.
            int conDuenio = mvc.perform(get(ruta).cookie(sesion))
                    .andReturn().getResponse().getStatus();
            assertThat(conDuenio).as("GET %s como dueño", ruta).isIn(403, 404);

            int anonimo = mvc.perform(get(ruta)).andReturn().getResponse().getStatus();
            assertThat(anonimo).as("GET %s anónimo", ruta).isGreaterThanOrEqualTo(400);
        }
    }

    @Test
    void la_cookie_de_sesion_es_secure() throws Exception {
        Cookie sesion = login();

        assertThat(sesion.getSecure()).as("SESSION Secure").isTrue();
        assertThat(sesion.isHttpOnly()).as("SESSION HttpOnly").isTrue();
    }

    @Test
    void las_respuestas_de_api_llevan_cache_control_no_store() throws Exception {
        mvc.perform(get("/api/me").cookie(login()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")));
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }

    @Test
    void el_limite_de_login_usa_la_ip_del_cliente_que_informa_el_proxy() throws Exception {
        String bloqueada = "203.0.113.10";
        for (int i = 0; i < 5; i++) {
            assertThat(loginReal(bloqueada, "incorrecta")).as("intento %d", i + 1).isEqualTo(401);
        }
        assertThat(loginReal(bloqueada, PASSWORD)).isEqualTo(429);

        // Another client behind the same proxy is not affected.
        assertThat(loginReal("203.0.113.11", PASSWORD)).isEqualTo(204);
    }

    /** POST /api/auth/login over real HTTP, as the reverse proxy would forward it. */
    private int loginReal(String ipCliente, String password) throws Exception {
        HttpResponse<String> csrfResp = http.send(HttpRequest.newBuilder(uri("/api/auth/csrf"))
                .header("X-Forwarded-For", ipCliente)
                .header("X-Forwarded-Proto", "https")
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResp.statusCode()).isEqualTo(200);
        Matcher token = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(csrfResp.body());
        assertThat(token.find()).as("token en %s", csrfResp.body()).isTrue();

        String body = "email=" + java.net.URLEncoder.encode(EMAIL, java.nio.charset.StandardCharsets.UTF_8)
                + "&password=" + password;
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("X-Forwarded-For", ipCliente)
                .header("X-Forwarded-Proto", "https")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Cookie", "XSRF-TOKEN=" + token.group(1))
                .header("X-XSRF-TOKEN", token.group(1))
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        return resp.statusCode();
    }

    private URI uri(String ruta) {
        return URI.create("http://localhost:" + port + ruta);
    }
}
