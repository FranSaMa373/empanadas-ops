package com.sanmartin.empanadas_backend.usuarios;

import com.jayway.jsonpath.JsonPath;
import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Revocation does not depend only on the after-commit hook (§6.3.7): when closing the sessions fails, the
 * committed change still answers 200 and every request re-checks the session's user against the database
 * (inactive or another role: 401). Its own context, because the session repository is a spy; real logins and
 * real double-submit CSRF like {@link UsuariosApiTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RevocacionSesionesApiTest {

    static final String DUENIO = "duenio@revocacion.test";
    static final String MARTA = "marta@revocacion.test";
    static final String EMPLEADO = "empleado@revocacion.test";
    static final String PASS = "clave-de-prueba-123";

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean JdbcIndexedSessionRepository sesiones;

    long duenioId;
    long martaId;
    long empleadoId;

    @BeforeEach
    void preparar() {
        jdbc.update("DELETE FROM spring_session");
        usuarios.deleteAll();
        duenioId = usuario("Dueño", DUENIO, Rol.DUENIO);
        martaId = usuario("Marta", MARTA, Rol.DUENIO);
        empleadoId = usuario("Ana", EMPLEADO, Rol.EMPLEADO);
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM spring_session");
        jdbc.update("DELETE FROM usuario WHERE email LIKE '%@revocacion.test'");
    }

    @Test
    void si_cerrar_las_sesiones_falla_desactivar_igual_es_200_y_su_sesion_vieja_es_401() throws Exception {
        Cookie yo = login(DUENIO);
        Cookie ana = login(EMPLEADO);
        doThrow(new IllegalStateException("session store down")).when(sesiones).findByPrincipalName(anyString());

        enviar(yo, post("/api/usuarios/{id}/desactivar", empleadoId), UUID.randomUUID().toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mvc.perform(get("/api/me").cookie(ana))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        // The rejected session is gone for good, and the owner's own session still works.
        mvc.perform(get("/api/me").cookie(ana)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(yo)).andExpect(status().isOk());
    }

    @Test
    void si_cerrar_las_sesiones_falla_un_duenio_degradado_ya_no_entra_a_api_usuarios() throws Exception {
        Cookie yo = login(DUENIO);
        Cookie marta = login(MARTA);
        mvc.perform(get("/api/usuarios").cookie(marta)).andExpect(status().isOk());
        doThrow(new IllegalStateException("session store down")).when(sesiones).findByPrincipalName(anyString());

        enviar(yo, put("/api/usuarios/{id}/rol", martaId), null,
                "{\"rol\":\"EMPLEADO\",\"version\":%d}".formatted(version(yo, martaId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("EMPLEADO"));

        mvc.perform(get("/api/usuarios").cookie(marta)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(marta)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios").cookie(yo)).andExpect(status().isOk());
    }

    @Test
    void desactivar_dos_veces_con_la_misma_clave_responde_lo_mismo_y_revoca_una_vez() throws Exception {
        Cookie yo = login(DUENIO);
        Cookie ana = login(EMPLEADO);
        String clave = UUID.randomUUID().toString();

        String primera = enviar(yo, post("/api/usuarios/{id}/desactivar", empleadoId), clave)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String segunda = enviar(yo, post("/api/usuarios/{id}/desactivar", empleadoId), clave)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(segunda).isEqualTo(primera);
        assertThat(JsonPath.<Boolean>read(primera, "$.activo")).isFalse();
        verify(sesiones, times(1)).findByPrincipalName(EMPLEADO);
        mvc.perform(get("/api/me").cookie(ana)).andExpect(status().isUnauthorized());
    }

    // ---------- helpers ----------

    private long usuario(String nombre, String email, Rol rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(PASS));
        u.setRol(rol);
        return usuarios.save(u).getId();
    }

    private long version(Cookie sesion, long id) throws Exception {
        String body = mvc.perform(get("/api/usuarios").cookie(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Number> v = JsonPath.read(body, "$[?(@.id==%d)].version".formatted(id));
        return v.getFirst().longValue();
    }

    private Cookie xsrf() throws Exception {
        Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrf).as("XSRF-TOKEN cookie").isNotNull();
        return xsrf;
    }

    private Cookie login(String email) throws Exception {
        Cookie xsrf = xsrf();
        MvcResult r = mvc.perform(post("/api/auth/login").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .param("email", email).param("password", PASS))
                .andExpect(status().isNoContent())
                .andReturn();
        Cookie sesion = r.getResponse().getCookie("SESSION");
        assertThat(sesion).as("SESSION cookie").isNotNull();
        return sesion;
    }

    private ResultActions enviar(Cookie sesion, MockHttpServletRequestBuilder request, String idempotencia)
            throws Exception {
        return enviar(sesion, request, idempotencia, null);
    }

    /** With that session, real double-submit CSRF and the given Idempotency-Key (a fresh one when null). */
    private ResultActions enviar(Cookie sesion, MockHttpServletRequestBuilder request, String idempotencia,
                                 String json) throws Exception {
        Cookie xsrf = xsrf();
        request.cookie(sesion, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                .header("Idempotency-Key", idempotencia == null ? UUID.randomUUID().toString() : idempotencia);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }
}
