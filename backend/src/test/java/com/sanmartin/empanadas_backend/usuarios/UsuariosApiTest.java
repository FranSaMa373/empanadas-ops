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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Own account (S1, S2), the password rule (S3) and the owner's user management (S4), over real logins:
 * every request carries a real {@code SESSION} cookie and real double-submit CSRF (see AbastecimientoApiTest),
 * so closing a user's sessions is observed as a 401 on that session's next request.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UsuariosApiTest {

    static final String DUENIO = "duenio@usuarios.test";
    static final String EMPLEADO = "empleado@usuarios.test";
    static final String PASS = "clave-de-prueba-123";
    static final String VALIDA = "nuevaclave123";
    static final String CONCURRENTE = "Alguien más lo modificó mientras lo editabas. Recargá y volvé a intentar.";
    static final String ULTIMO_DUENIO = "Tiene que quedar al menos un dueño activo.";
    /** Failed logins count per IP in the shared context: each one comes from its own address. */
    static final AtomicInteger IPS = new AtomicInteger();

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;

    long duenioId;
    long empleadoId;

    @BeforeEach
    void preparar() {
        // The last-owner guard counts every active owner: start from no users at all (like AuthFlowTest).
        jdbc.update("DELETE FROM spring_session");
        usuarios.deleteAll();
        duenioId = usuario("Dueño", DUENIO, Rol.DUENIO);
        empleadoId = usuario("Ana", EMPLEADO, Rol.EMPLEADO);
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM spring_session");
        jdbc.update("DELETE FROM usuario WHERE email LIKE '%@usuarios.test'");
    }

    // ---------- own account: alias (S1) ----------

    @Test
    void me_tiene_id_y_muestra_el_alias_nuevo_recortado() throws Exception {
        Cookie yo = login(DUENIO, PASS);

        enviar(yo, put("/api/me/nombre"), "{\"nombre\":\"  Marcelo  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Marcelo"))
                .andExpect(jsonPath("$.email").value(DUENIO))
                .andExpect(jsonPath("$.rol").value("DUENIO"))
                .andExpect(jsonPath("$.id").value(duenioId));

        mvc.perform(get("/api/me").cookie(yo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(duenioId))
                .andExpect(jsonPath("$.nombre").value("Marcelo"))
                .andExpect(jsonPath("$.email").value(DUENIO))
                .andExpect(jsonPath("$.rol").value("DUENIO"));
    }

    @Test
    void un_empleado_tambien_cambia_su_alias() throws Exception {
        Cookie ana = login(EMPLEADO, PASS);

        enviar(ana, put("/api/me/nombre"), "{\"nombre\":\"Anita\"}").andExpect(status().isOk());

        mvc.perform(get("/api/me").cookie(ana)).andExpect(jsonPath("$.nombre").value("Anita"));
    }

    @Test
    void alias_vacio_o_de_mas_de_60_es_400_y_no_cambia_nada() throws Exception {
        Cookie yo = login(DUENIO, PASS);

        for (String malo : new String[]{"   ", "x".repeat(61)}) {
            enviar(yo, put("/api/me/nombre"), "{\"nombre\":\"%s\"}".formatted(malo))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value("El alias necesita entre 1 y 60 caracteres."));
        }
        mvc.perform(get("/api/me").cookie(yo)).andExpect(jsonPath("$.nombre").value("Dueño"));

        enviar(yo, put("/api/me/nombre"), "{\"nombre\":\"%s\"}".formatted("y".repeat(60)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("y".repeat(60)));
    }

    // ---------- own account: password (S2, S3) ----------

    @Test
    void cambiar_mi_contrasenia_conserva_esta_sesion_con_id_nuevo_y_cierra_las_otras() throws Exception {
        Cookie esta = login(EMPLEADO, PASS);
        Cookie otra = login(EMPLEADO, PASS);
        Cookie ajena = login(DUENIO, PASS);

        Cookie rotada = enviar(esta, put("/api/me/password"), "{\"actual\":\"%s\",\"nueva\":\"%s\"}".formatted(PASS, VALIDA))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("SESSION");

        // Same session, new id (fixation): the old id no longer opens it.
        assertThat(rotada).as("rotated SESSION cookie").isNotNull();
        assertThat(rotada.getValue()).isNotEqualTo(esta.getValue());
        mvc.perform(get("/api/me").cookie(rotada)).andExpect(status().isOk());
        mvc.perform(get("/api/me").cookie(esta)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(otra)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(ajena)).andExpect(status().isOk());
        assertThat(intentarLogin(EMPLEADO, PASS)).isEqualTo(401);
        login(EMPLEADO, VALIDA);
    }

    @Test
    void contrasenia_actual_incorrecta_es_400_y_no_cambia_ni_cierra_nada() throws Exception {
        Cookie esta = login(EMPLEADO, PASS);
        Cookie otra = login(EMPLEADO, PASS);

        enviar(esta, put("/api/me/password"), "{\"actual\":\"otra-cosa-123\",\"nueva\":\"%s\"}".formatted(VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("La contraseña actual no es correcta."));

        mvc.perform(get("/api/me").cookie(esta)).andExpect(status().isOk());
        mvc.perform(get("/api/me").cookie(otra)).andExpect(status().isOk());
        assertThat(intentarLogin(EMPLEADO, VALIDA)).isEqualTo(401);
        login(EMPLEADO, PASS);
    }

    @Test
    void cinco_contrasenias_actuales_incorrectas_bloquean_el_cambio_con_429_antes_de_mirar_la_clave() throws Exception {
        Cookie esta = login(EMPLEADO, PASS);
        String hash = usuarios.findById(empleadoId).orElseThrow().getPasswordHash();

        for (int i = 0; i < 5; i++) {
            enviar(esta, put("/api/me/password"), "{\"actual\":\"mala-clave-%d\",\"nueva\":\"%s\"}".formatted(i, VALIDA))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("La contraseña actual no es correcta."));
        }
        enviar(esta, put("/api/me/password"), "{\"actual\":\"mala-clave-6\",\"nueva\":\"%s\"}".formatted(VALIDA))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.detail").value(
                        "Demasiados intentos con la contraseña actual. Esperá unos minutos y volvé a intentar."));
        // Blocked before BCrypt: not even the right one gets through.
        enviar(esta, put("/api/me/password"), "{\"actual\":\"%s\",\"nueva\":\"%s\"}".formatted(PASS, VALIDA))
                .andExpect(status().isTooManyRequests());

        assertThat(Long.parseLong(enviar(esta, put("/api/me/password"),
                "{\"actual\":\"%s\",\"nueva\":\"%s\"}".formatted(PASS, VALIDA))
                .andReturn().getResponse().getHeader("Retry-After"))).isBetween(1L, 900L);
        assertThat(usuarios.findById(empleadoId).orElseThrow().getPasswordHash()).isEqualTo(hash);
        mvc.perform(get("/api/me").cookie(esta)).andExpect(status().isOk());
        // Per user: another user is not blocked.
        Cookie duenio = login(DUENIO, PASS);
        enviar(duenio, put("/api/me/password"), "{\"actual\":\"mala\",\"nueva\":\"%s\"}".formatted(VALIDA))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cambiar_mi_alias_ignora_rol_activo_e_id_del_cuerpo() throws Exception {
        Cookie ana = login(EMPLEADO, PASS);
        long version = usuarios.findById(empleadoId).orElseThrow().getVersion();

        enviar(ana, put("/api/me/nombre"), "{\"nombre\":\"Anita\",\"rol\":\"DUENIO\",\"activo\":false,\"id\":%d}".formatted(duenioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Anita"))
                .andExpect(jsonPath("$.rol").value("EMPLEADO"))
                .andExpect(jsonPath("$.id").value(empleadoId));

        mvc.perform(get("/api/usuarios").cookie(ana)).andExpect(status().isForbidden());
        Usuario ana2 = usuarios.findById(empleadoId).orElseThrow();
        assertThat(ana2.getRol()).isEqualTo(Rol.EMPLEADO);
        assertThat(ana2.isActivo()).isTrue();
        assertThat(ana2.getVersion()).isEqualTo(version + 1);
        Usuario duenio = usuarios.findById(duenioId).orElseThrow();
        assertThat(duenio.getNombre()).isEqualTo("Dueño");
        assertThat(duenio.getRol()).isEqualTo(Rol.DUENIO);
    }

    @Test
    void la_regla_de_contrasenia_nombra_lo_que_falta_y_no_cambia_nada() throws Exception {
        Cookie esta = login(EMPLEADO, PASS);
        Cookie otra = login(EMPLEADO, PASS);

        String[][] casos = {
                {"abcdef123", "La contraseña necesita al menos 10 caracteres."},
                {"abcdefgh12", "La contraseña necesita al menos 3 números."},
                {"abcd efg123", "La contraseña no puede tener espacios."},
                {"ab 1", "La contraseña necesita al menos 10 caracteres, 3 números y ningún espacio."}};
        for (String[] caso : casos) {
            enviar(esta, put("/api/me/password"), "{\"actual\":\"%s\",\"nueva\":\"%s\"}".formatted(PASS, caso[0]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(caso[1]));
        }
        // Nothing changed: the other session lives and the old password still is the current one.
        mvc.perform(get("/api/me").cookie(otra)).andExpect(status().isOk());

        enviar(esta, put("/api/me/password"), "{\"actual\":\"%s\",\"nueva\":\"abcdefg123\"}".formatted(PASS))
                .andExpect(status().isNoContent());
        login(EMPLEADO, "abcdefg123");
    }

    // ---------- owner: permissions ----------

    @Test
    void un_empleado_recibe_403_en_api_usuarios() throws Exception {
        Cookie ana = login(EMPLEADO, PASS);

        mvc.perform(get("/api/usuarios").cookie(ana)).andExpect(status().isForbidden());
        enviar(ana, post("/api/usuarios"), nuevo("otro@usuarios.test", "Otro", "DUENIO", VALIDA))
                .andExpect(status().isForbidden());
        enviar(ana, put("/api/usuarios/{id}/rol", empleadoId), "{\"rol\":\"DUENIO\",\"version\":0}")
                .andExpect(status().isForbidden());
        enviar(ana, post("/api/usuarios/{id}/desactivar", duenioId), "").andExpect(status().isForbidden());
        enviar(ana, put("/api/usuarios/{id}/password", duenioId), "{\"password\":\"%s\",\"version\":0}".formatted(VALIDA))
                .andExpect(status().isForbidden());

        Cookie duenio = login(DUENIO, PASS);
        listar(duenio).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.email=='%s')].rol".formatted(EMPLEADO)).value("EMPLEADO"))
                .andExpect(jsonPath("$[?(@.email=='%s')].activo".formatted(DUENIO)).value(true));
        mvc.perform(get("/api/me").cookie(duenio)).andExpect(status().isOk());
    }

    @Test
    void la_lista_trae_lo_necesario_y_nunca_el_hash() throws Exception {
        Cookie yo = login(DUENIO, PASS);

        String body = listar(yo)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].email").isString())
                .andExpect(jsonPath("$[0].nombre").isString())
                .andExpect(jsonPath("$[0].rol").isString())
                .andExpect(jsonPath("$[0].activo").isBoolean())
                .andExpect(jsonPath("$[0].version").isNumber())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("$2a$").doesNotContain("password");
    }

    // ---------- owner: create ----------

    @Test
    void el_duenio_crea_un_usuario_con_email_normalizado_que_puede_entrar() throws Exception {
        Cookie yo = login(DUENIO, PASS);

        enviar(yo, post("/api/usuarios"), nuevo("  Nuevo@Usuarios.TEST ", "  Marcelo ", "DUENIO", VALIDA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("nuevo@usuarios.test"))
                .andExpect(jsonPath("$.nombre").value("Marcelo"))
                .andExpect(jsonPath("$.rol").value("DUENIO"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.version").isNumber())
                .andExpect(jsonPath("$.password").doesNotExist());

        Cookie nuevo = login("nuevo@usuarios.test", VALIDA);
        mvc.perform(get("/api/usuarios").cookie(nuevo)).andExpect(status().isOk());
        listar(yo).andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void email_duplicado_es_409_y_no_crea_nada() throws Exception {
        Cookie yo = login(DUENIO, PASS);

        enviar(yo, post("/api/usuarios"), nuevo(" EMPLEADO@usuarios.test", "Otra Ana", "EMPLEADO", VALIDA))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Ya existe un usuario con ese email."));

        listar(yo).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.email=='%s')].nombre".formatted(EMPLEADO)).value("Ana"));
        login(EMPLEADO, PASS);
    }

    @Test
    void crear_con_contrasenia_alias_o_email_invalidos_es_400_y_no_crea_nada() throws Exception {
        Cookie yo = login(DUENIO, PASS);

        enviar(yo, post("/api/usuarios"), nuevo("nuevo@usuarios.test", "Nuevo", "EMPLEADO", "corta12"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La contraseña necesita al menos 10 caracteres y 3 números."));
        enviar(yo, post("/api/usuarios"), nuevo("nuevo@usuarios.test", " ", "EMPLEADO", VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El alias necesita entre 1 y 60 caracteres."));
        enviar(yo, post("/api/usuarios"), nuevo("no-es-un-email", "Nuevo", "EMPLEADO", VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El email no es válido."));

        listar(yo).andExpect(jsonPath("$", hasSize(2)));
        assertThat(intentarLogin("nuevo@usuarios.test", VALIDA)).isEqualTo(401);
    }

    // ---------- owner: alias, role, version ----------

    @Test
    void editar_el_alias_de_otro_y_version_vieja_es_409_sin_cambios() throws Exception {
        Cookie yo = login(DUENIO, PASS);
        long version = version(yo, empleadoId);

        enviar(yo, put("/api/usuarios/{id}/nombre", empleadoId), "{\"nombre\":\" Anita \",\"version\":%d}".formatted(version))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Anita"))
                .andExpect(jsonPath("$.version").value(version + 1));

        enviar(yo, put("/api/usuarios/{id}/nombre", empleadoId), "{\"nombre\":\"Otra\",\"version\":%d}".formatted(version))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(CONCURRENTE));
        enviar(yo, put("/api/usuarios/{id}/rol", empleadoId), "{\"rol\":\"DUENIO\",\"version\":%d}".formatted(version))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(CONCURRENTE));
        enviar(yo, put("/api/usuarios/{id}/password", empleadoId), "{\"password\":\"%s\",\"version\":%d}".formatted(VALIDA, version))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(CONCURRENTE));

        listar(yo).andExpect(jsonPath("$[?(@.id==%d)].nombre".formatted(empleadoId)).value("Anita"))
                .andExpect(jsonPath("$[?(@.id==%d)].rol".formatted(empleadoId)).value("EMPLEADO"))
                .andExpect(jsonPath("$[?(@.id==%d)].version".formatted(empleadoId)).value((int) (version + 1)));
        login(EMPLEADO, PASS);
    }

    @Test
    void usuario_inexistente_es_404() throws Exception {
        Cookie yo = login(DUENIO, PASS);

        enviar(yo, put("/api/usuarios/{id}/nombre", 999_999), "{\"nombre\":\"X\",\"version\":0}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe el usuario."));
    }

    @Test
    void cambiar_el_rol_cierra_las_sesiones_de_ese_usuario() throws Exception {
        Cookie yo = login(DUENIO, PASS);
        Cookie ana = login(EMPLEADO, PASS);

        enviar(yo, put("/api/usuarios/{id}/rol", empleadoId), "{\"rol\":\"DUENIO\",\"version\":%d}".formatted(version(yo, empleadoId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("DUENIO"));

        mvc.perform(get("/api/me").cookie(ana)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(yo)).andExpect(status().isOk());
        Cookie anaDuenia = login(EMPLEADO, PASS);
        mvc.perform(get("/api/usuarios").cookie(anaDuenia)).andExpect(status().isOk());
    }

    @Test
    void no_se_puede_degradar_al_ultimo_duenio_activo() throws Exception {
        Cookie yo = login(DUENIO, PASS);
        long version = version(yo, duenioId);

        enviar(yo, put("/api/usuarios/{id}/rol", duenioId), "{\"rol\":\"EMPLEADO\",\"version\":%d}".formatted(version))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(ULTIMO_DUENIO));

        listar(yo).andExpect(jsonPath("$[?(@.id==%d)].rol".formatted(duenioId)).value("DUENIO"))
                .andExpect(jsonPath("$[?(@.id==%d)].version".formatted(duenioId)).value((int) version));
    }

    @Test
    void con_otro_duenio_activo_puedo_degradarme_y_mi_sesion_se_cierra() throws Exception {
        long otroId = usuario("Marta", "marta@usuarios.test", Rol.DUENIO);
        Cookie yo = login(DUENIO, PASS);

        enviar(yo, put("/api/usuarios/{id}/rol", duenioId), "{\"rol\":\"EMPLEADO\",\"version\":%d}".formatted(version(yo, duenioId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("EMPLEADO"));

        // The session held the owner's role: it is closed too.
        mvc.perform(get("/api/me").cookie(yo)).andExpect(status().isUnauthorized());
        Cookie marta = login("marta@usuarios.test", PASS);
        listar(marta).andExpect(jsonPath("$[?(@.id==%d)].rol".formatted(duenioId)).value("EMPLEADO"))
                .andExpect(jsonPath("$[?(@.id==%d)].rol".formatted(otroId)).value("DUENIO"));
    }

    @Test
    void dos_duenios_que_se_degradan_a_la_vez_dejan_uno_activo_sin_500() throws Exception {
        long martaId = usuario("Marta", "marta@usuarios.test", Rol.DUENIO);
        Cookie yo = login(DUENIO, PASS);
        Cookie marta = login("marta@usuarios.test", PASS);
        long miVersion = version(yo, duenioId);
        long suVersion = version(yo, martaId);

        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> mio = hilos.submit(() -> {
                largada.await();
                return enviar(yo, put("/api/usuarios/{id}/rol", martaId),
                        "{\"rol\":\"EMPLEADO\",\"version\":%d}".formatted(suVersion))
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> suyo = hilos.submit(() -> {
                largada.await();
                return enviar(marta, put("/api/usuarios/{id}/rol", duenioId),
                        "{\"rol\":\"EMPLEADO\",\"version\":%d}".formatted(miVersion))
                        .andReturn().getResponse().getStatus();
            });
            largada.countDown();
            // The loser is refused either by the last-owner guard (409) or, if the winner committed
            // before its request passed the session recheck, as an owner no more (401). Never a 500.
            List<Integer> estados = List.of(mio.get(30, TimeUnit.SECONDS), suyo.get(30, TimeUnit.SECONDS));
            assertThat(estados).filteredOn(e -> e == 200).hasSize(1);
            assertThat(estados).filteredOn(e -> e != 200).singleElement().isIn(401, 409);
        } finally {
            hilos.shutdownNow();
        }

        assertThat(usuarios.findAll()).filteredOn(u -> u.getRol() == Rol.DUENIO && u.isActivo()).hasSize(1);
    }

    // ---------- owner: deactivate / reactivate ----------

    @Test
    void no_puedo_desactivarme_a_mi_mismo() throws Exception {
        usuario("Marta", "marta@usuarios.test", Rol.DUENIO);
        Cookie yo = login(DUENIO, PASS);

        enviar(yo, post("/api/usuarios/{id}/desactivar", duenioId), "")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No podés desactivarte a vos mismo."));

        listar(yo).andExpect(jsonPath("$[?(@.id==%d)].activo".formatted(duenioId)).value(true));
    }

    @Test
    void desactivar_cierra_sus_sesiones_y_no_puede_entrar_hasta_reactivarlo() throws Exception {
        Cookie yo = login(DUENIO, PASS);
        Cookie ana = login(EMPLEADO, PASS);
        Cookie anaOtra = login(EMPLEADO, PASS);

        enviar(yo, post("/api/usuarios/{id}/desactivar", empleadoId), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mvc.perform(get("/api/me").cookie(ana)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(anaOtra)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(yo)).andExpect(status().isOk());
        assertThat(intentarLogin(EMPLEADO, PASS)).isEqualTo(401);

        // Again: nothing to do, same answer.
        enviar(yo, post("/api/usuarios/{id}/desactivar", empleadoId), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        enviar(yo, post("/api/usuarios/{id}/reactivar", empleadoId), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
        login(EMPLEADO, PASS);
    }

    @Test
    void desactivar_a_otro_duenio_vale_si_queda_uno() throws Exception {
        long otroId = usuario("Marta", "marta@usuarios.test", Rol.DUENIO);
        Cookie yo = login(DUENIO, PASS);
        Cookie marta = login("marta@usuarios.test", PASS);

        enviar(yo, post("/api/usuarios/{id}/desactivar", otroId), "").andExpect(status().isOk());

        mvc.perform(get("/api/me").cookie(marta)).andExpect(status().isUnauthorized());
    }

    // ---------- owner: reset another's password ----------

    @Test
    void poner_una_contrasenia_nueva_a_otro_cierra_sus_sesiones() throws Exception {
        Cookie yo = login(DUENIO, PASS);
        Cookie ana = login(EMPLEADO, PASS);
        long version = version(yo, empleadoId);

        enviar(yo, put("/api/usuarios/{id}/password", empleadoId), "{\"password\":\"abcdefgh12\",\"version\":%d}".formatted(version))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La contraseña necesita al menos 3 números."));
        mvc.perform(get("/api/me").cookie(ana)).andExpect(status().isOk());

        enviar(yo, put("/api/usuarios/{id}/password", empleadoId), "{\"password\":\"%s\",\"version\":%d}".formatted(VALIDA, version))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(empleadoId))
                .andExpect(content().string(not(containsString("$2a$"))));

        mvc.perform(get("/api/me").cookie(ana)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").cookie(yo)).andExpect(status().isOk());
        assertThat(intentarLogin(EMPLEADO, PASS)).isEqualTo(401);
        login(EMPLEADO, VALIDA);
    }

    @Test
    void el_duenio_que_se_pone_su_propia_contrasenia_conserva_esta_sesion_y_cierra_las_otras() throws Exception {
        Cookie esta = login(DUENIO, PASS);
        Cookie otra = login(DUENIO, PASS);

        enviar(esta, put("/api/usuarios/{id}/password", duenioId), "{\"password\":\"%s\",\"version\":%d}".formatted(VALIDA, version(esta, duenioId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(duenioId));

        mvc.perform(get("/api/me").cookie(esta)).andExpect(status().isOk());
        mvc.perform(get("/api/me").cookie(otra)).andExpect(status().isUnauthorized());
        assertThat(intentarLogin(DUENIO, PASS)).isEqualTo(401);
        login(DUENIO, VALIDA);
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

    private static String nuevo(String email, String nombre, String rol, String password) {
        return "{\"email\":\"%s\",\"nombre\":\"%s\",\"rol\":\"%s\",\"password\":\"%s\"}".formatted(email, nombre, rol, password);
    }

    private ResultActions listar(Cookie sesion) throws Exception {
        return mvc.perform(get("/api/usuarios").cookie(sesion)).andExpect(status().isOk());
    }

    private long version(Cookie sesion, long id) throws Exception {
        String body = listar(sesion).andReturn().getResponse().getContentAsString();
        java.util.List<Number> v = JsonPath.read(body, "$[?(@.id==%d)].version".formatted(id));
        return v.getFirst().longValue();
    }

    private Cookie xsrf() throws Exception {
        Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrf).as("XSRF-TOKEN cookie").isNotNull();
        return xsrf;
    }

    private Cookie login(String email, String password) throws Exception {
        Cookie xsrf = xsrf();
        MvcResult r = mvc.perform(post("/api/auth/login").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .param("email", email).param("password", password))
                .andExpect(status().isNoContent())
                .andReturn();
        Cookie sesion = r.getResponse().getCookie("SESSION");
        assertThat(sesion).as("SESSION cookie").isNotNull();
        return sesion;
    }

    /** A login that may fail, from an address of its own (the rate limit counts failures per IP). */
    private int intentarLogin(String email, String password) throws Exception {
        Cookie xsrf = xsrf();
        String ip = "10.77.%d.%d".formatted(IPS.get() / 250, IPS.getAndIncrement() % 250 + 1);
        return mvc.perform(post("/api/auth/login").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .with(r -> {
                            r.setRemoteAddr(ip);
                            return r;
                        })
                        .param("email", email).param("password", password))
                .andReturn().getResponse().getStatus();
    }

    /** With that session, real double-submit CSRF and a fresh Idempotency-Key. */
    private ResultActions enviar(Cookie sesion, MockHttpServletRequestBuilder request, String json) throws Exception {
        Cookie xsrf = xsrf();
        request.cookie(sesion, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                .header("Idempotency-Key", UUID.randomUUID().toString());
        if (!json.isEmpty()) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }
}
