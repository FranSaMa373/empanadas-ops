package com.sanmartin.empanadas_backend.demo;

import com.jayway.jsonpath.JsonPath;
import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The demo users (S3) and their protection (S4) under {@code prod,demo}, the profiles the demo backend runs
 * with: no BOOTSTRAP_OWNER_* is set, so this context also proves that prod + demo starts without them and
 * without tripping the example-secrets guard. Every refused change answers the API's ProblemDetail (409)
 * and leaves the account as it was (row and password).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "demo"})
@Import(TestcontainersConfiguration.class)
class CuentasDemoApiTest {

    private static final String VISITANTE = "visitante@cuentasdemo.test";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    ClienteDemo cliente;
    long duenioId;
    long empleadoId;

    @BeforeEach
    void preparar() {
        cliente = new ClienteDemo(mvc);
        duenioId = idDe(ClienteDemo.DUENIO);
        empleadoId = idDe(ClienteDemo.EMPLEADO);
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM usuario WHERE email = ?", VISITANTE);
    }

    // ---------- S3: the two published users ----------

    @Test
    void los_dos_usuarios_demo_existen_con_su_rol_y_alias_y_entran_con_la_clave_publicada() throws Exception {
        Cookie duenio = cliente.login(ClienteDemo.DUENIO, ClienteDemo.PASSWORD);
        mvc.perform(get("/api/me").cookie(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ClienteDemo.DUENIO))
                .andExpect(jsonPath("$.nombre").value("Dueño Demo"))
                .andExpect(jsonPath("$.rol").value("DUENIO"));

        Cookie empleado = cliente.login(ClienteDemo.EMPLEADO, ClienteDemo.PASSWORD);
        mvc.perform(get("/api/me").cookie(empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ClienteDemo.EMPLEADO))
                .andExpect(jsonPath("$.nombre").value("Empleado Demo"))
                .andExpect(jsonPath("$.rol").value("EMPLEADO"));
    }

    @Test
    void el_empleado_demo_no_llega_a_las_areas_del_duenio_pero_si_a_pedidos() throws Exception {
        Cookie empleado = cliente.login(ClienteDemo.EMPLEADO, ClienteDemo.PASSWORD);
        for (String ruta : new String[]{"/api/insumos", "/api/compras", "/api/productos", "/api/stock/saldos?tipo=INSUMO",
                "/api/catalogo/tarifas", "/api/catalogo/margenes", "/api/finanzas/costos-fijos", "/api/finanzas/equilibrio",
                "/api/usuarios", "/api/pedidos/configuracion", "/api/pedidos/cierre"}) {
            mvc.perform(get(ruta).cookie(empleado))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
        mvc.perform(get("/api/pedidos").cookie(empleado)).andExpect(status().isOk());
        mvc.perform(get("/api/pedidos/toma").cookie(empleado)).andExpect(status().isOk());
    }

    // ---------- S4: nobody changes them, not even themselves ----------

    @Test
    void el_duenio_no_puede_renombrar_cambiar_rol_poner_clave_ni_desactivar_a_las_cuentas_demo() throws Exception {
        Cookie duenio = cliente.login(ClienteDemo.DUENIO, ClienteDemo.PASSWORD);
        for (long id : new long[]{duenioId, empleadoId}) {
            Map<String, Object> antes = fila(id);
            long version = ((Number) antes.get("version")).longValue();

            rechazada(cliente.enviar(duenio, put("/api/usuarios/{id}/nombre", id),
                    "{\"nombre\":\"Otro alias\",\"version\":%d}".formatted(version)));
            rechazada(cliente.enviar(duenio, put("/api/usuarios/{id}/rol", id),
                    "{\"rol\":\"%s\",\"version\":%d}".formatted(id == duenioId ? "EMPLEADO" : "DUENIO", version)));
            rechazada(cliente.enviar(duenio, put("/api/usuarios/{id}/password", id),
                    "{\"password\":\"otraclave123\",\"version\":%d}".formatted(version)));
            rechazada(cliente.enviar(duenio, post("/api/usuarios/{id}/desactivar", id), ""));

            assertThat(fila(id)).as("usuario %d sin cambios", id).isEqualTo(antes);
        }
        // Both still log in with the published password, and the owner's session was not closed.
        mvc.perform(get("/api/me").cookie(duenio)).andExpect(status().isOk());
        cliente.login(ClienteDemo.EMPLEADO, ClienteDemo.PASSWORD);
    }

    @Test
    void cada_cuenta_demo_no_puede_cambiar_su_propio_alias_ni_su_clave_en_mi_cuenta() throws Exception {
        for (String email : new String[]{ClienteDemo.DUENIO, ClienteDemo.EMPLEADO}) {
            long id = idDe(email);
            Map<String, Object> antes = fila(id);
            Cookie yo = cliente.login(email, ClienteDemo.PASSWORD);

            rechazada(cliente.enviar(yo, put("/api/me/nombre"), "{\"nombre\":\"Hackeado\"}"));
            rechazada(cliente.enviar(yo, put("/api/me/password"),
                    "{\"actual\":\"%s\",\"nueva\":\"otraclave123\"}".formatted(ClienteDemo.PASSWORD)));

            assertThat(fila(id)).as("%s sin cambios", email).isEqualTo(antes);
            mvc.perform(get("/api/me").cookie(yo)).andExpect(status().isOk());
            cliente.login(email, ClienteDemo.PASSWORD);
        }
    }

    @Test
    void un_usuario_creado_por_un_visitante_se_administra_normalmente() throws Exception {
        Cookie duenio = cliente.login(ClienteDemo.DUENIO, ClienteDemo.PASSWORD);
        String creado = cliente.enviar(duenio, post("/api/usuarios"),
                        "{\"email\":\"%s\",\"nombre\":\"Visitante\",\"rol\":\"EMPLEADO\",\"password\":\"clave12345\"}"
                                .formatted(VISITANTE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(creado, "$.id")).longValue();

        cliente.enviar(duenio, put("/api/usuarios/{id}/nombre", id), "{\"nombre\":\"Visita\",\"version\":%d}"
                        .formatted(version(id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Visita"));
        cliente.enviar(duenio, put("/api/usuarios/{id}/rol", id), "{\"rol\":\"DUENIO\",\"version\":%d}"
                        .formatted(version(id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("DUENIO"));
        cliente.enviar(duenio, put("/api/usuarios/{id}/password", id), "{\"password\":\"nueva123456\",\"version\":%d}"
                        .formatted(version(id)))
                .andExpect(status().isOk());

        Cookie visitante = cliente.login(VISITANTE, "nueva123456");
        cliente.enviar(visitante, put("/api/me/nombre"), "{\"nombre\":\"Yo mismo\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Yo mismo"));
        cliente.enviar(visitante, put("/api/me/password"), "{\"actual\":\"nueva123456\",\"nueva\":\"otra1234567\"}")
                .andExpect(status().isNoContent());

        cliente.enviar(duenio, post("/api/usuarios/{id}/desactivar", id), "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
    }

    private void rechazada(ResultActions resultado) throws Exception {
        resultado.andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflicto"))
                .andExpect(jsonPath("$.detail").value(ClienteDemo.PROTEGIDA));
    }

    private long idDe(String email) {
        Long id = jdbc.query("SELECT id FROM usuario WHERE email = ?", rs -> rs.next() ? rs.getLong(1) : null, email);
        assertThat(id).as("usuario %s", email).isNotNull();
        return id;
    }

    private long version(long id) {
        return jdbc.queryForObject("SELECT version FROM usuario WHERE id = ?", Long.class, id);
    }

    private Map<String, Object> fila(long id) {
        return jdbc.queryForMap("SELECT nombre, email, rol, activo, password_hash, version FROM usuario WHERE id = ?", id);
    }
}
