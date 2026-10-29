package com.sanmartin.empanadas_backend;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthFlowTest {

    private static final String EMAIL = "duenio@test.com";
    private static final String PASSWORD = "secreta123";
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";

    @Autowired
    MockMvc mvc;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PasswordEncoder passwordEncoder;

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
        MvcResult result = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();

        Cookie csrf = result.getResponse().getCookie(CSRF_COOKIE);
        assertThat(csrf).as("cookie %s", CSRF_COOKIE).isNotNull();
        return csrf;
    }

    private Cookie login() throws Exception {
        Cookie csrf = csrfCookie();

        MvcResult result = mvc.perform(post("/api/auth/login")
                        .cookie(csrf)
                        .header(CSRF_HEADER, csrf.getValue())
                        .param("email", EMAIL)
                        .param("password", PASSWORD))
                .andExpect(status().isNoContent())
                .andReturn();

        Cookie sesion = result.getResponse().getCookie("SESSION");
        assertThat(sesion).as("cookie SESSION").isNotNull();
        return sesion;
    }

    @Test
    void el_endpoint_csrf_devuelve_token_y_cookie() throws Exception {
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(CSRF_COOKIE))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.headerName").value(CSRF_HEADER));
    }

    @Test
    void sin_sesion_devuelve_401_problem_detail() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("No autorizado"))
                // requestCache deshabilitado: un anónimo no debe crear sesión.
                .andExpect(cookie().doesNotExist("SESSION"));
    }



    @Test
    void login_valido_permite_acceder_a_me() throws Exception {
        Cookie sesion = login();

        mvc.perform(get("/api/me").cookie(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.rol").value("DUENIO"));
    }

    @Test
    void password_incorrecta_devuelve_401() throws Exception {
        Cookie csrf = csrfCookie();

        mvc.perform(post("/api/auth/login")
                        .cookie(csrf)
                        .header(CSRF_HEADER, csrf.getValue())
                        .param("email", EMAIL)
                        .param("password", "incorrecta"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_sin_csrf_devuelve_403_problem_detail() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .param("email", EMAIL)
                        .param("password", PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void usuario_inactivo_devuelve_401() throws Exception {
        Usuario duenio = usuarios.findByEmail(EMAIL).orElseThrow();
        duenio.setActivo(false);
        usuarios.save(duenio);

        Cookie csrf = csrfCookie();

        mvc.perform(post("/api/auth/login")
                        .cookie(csrf)
                        .header(CSRF_HEADER, csrf.getValue())
                        .param("email", EMAIL)
                        .param("password", PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ruta_inexistente_devuelve_404_problem_detail() throws Exception {
        mvc.perform(get("/api/no-existe").cookie(login()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }
}
