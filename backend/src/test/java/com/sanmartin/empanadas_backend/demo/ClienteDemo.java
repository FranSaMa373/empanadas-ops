package com.sanmartin.empanadas_backend.demo;

import jakarta.servlet.http.Cookie;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Real logins against MockMvc (no spring-security-test post-processors, like PerfilProdTest): a
 * {@code SESSION} cookie, double-submit CSRF and a fresh Idempotency-Key per command.
 */
record ClienteDemo(MockMvc mvc) {

    static final String DUENIO = "duenio@demo.com";
    static final String EMPLEADO = "empleado@demo.com";
    static final String PASSWORD = "empanadas123";
    static final String PROTEGIDA = "Las cuentas de demostración no se pueden modificar.";

    Cookie xsrf() throws Exception {
        Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrf).as("XSRF-TOKEN cookie").isNotNull();
        return xsrf;
    }

    /** The status of a login attempt and, on success, its session cookie. */
    Cookie login(String email, String password) throws Exception {
        Cookie xsrf = xsrf();
        var respuesta = mvc.perform(post("/api/auth/login").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                .param("email", email).param("password", password)).andReturn().getResponse();
        assertThat(respuesta.getStatus()).as("login de %s", email).isEqualTo(204);
        Cookie sesion = respuesta.getCookie("SESSION");
        assertThat(sesion).as("SESSION cookie").isNotNull();
        return sesion;
    }

    ResultActions enviar(Cookie sesion, MockHttpServletRequestBuilder request, String json) throws Exception {
        Cookie xsrf = xsrf();
        request.cookie(sesion, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                .header("Idempotency-Key", UUID.randomUUID().toString());
        if (!json.isEmpty()) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }
}
