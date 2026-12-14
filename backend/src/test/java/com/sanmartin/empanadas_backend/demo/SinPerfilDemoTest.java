package com.sanmartin.empanadas_backend.demo;

import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Without the {@code demo} profile (S2, S4): nothing is loaded when the app is ready, no demo user is created,
 * and an account that happens to use a demo email is managed like any other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SinPerfilDemoTest {

    private static final String JEFE = "jefe@sinperfil.test";
    private static final String CLAVE = "clave-de-prueba-123";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired ConfigurableApplicationContext context;

    @BeforeEach
    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM spring_session");
        jdbc.update("DELETE FROM usuario WHERE email IN (?, ?, ?)", JEFE, ClienteDemo.DUENIO, ClienteDemo.EMPLEADO);
    }

    @Test
    void al_estar_lista_no_carga_datos_ni_crea_usuarios_demo() {
        long insumos = contar("SELECT count(*) FROM insumo");
        long pedidos = contar("SELECT count(*) FROM pedido");

        context.publishEvent(new ApplicationReadyEvent(new SpringApplication(), new String[0], context, Duration.ZERO));

        assertThat(contar("SELECT count(*) FROM usuario WHERE email LIKE '%@demo.com'")).isZero();
        assertThat(contar("SELECT count(*) FROM configuracion WHERE clave LIKE 'demo.%'")).isZero();
        assertThat(contar("SELECT count(*) FROM insumo")).isEqualTo(insumos);
        assertThat(contar("SELECT count(*) FROM pedido")).isEqualTo(pedidos);
    }

    @Test
    void una_cuenta_con_email_demo_se_administra_como_cualquier_otra() throws Exception {
        usuario("Jefe", JEFE, Rol.DUENIO);
        long id = usuario("Dueño Demo", ClienteDemo.DUENIO, Rol.EMPLEADO);
        ClienteDemo cliente = new ClienteDemo(mvc);

        Cookie demo = cliente.login(ClienteDemo.DUENIO, CLAVE);
        cliente.enviar(demo, put("/api/me/nombre"), "{\"nombre\":\"Otro\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Otro"));
        cliente.enviar(demo, put("/api/me/password"), "{\"actual\":\"%s\",\"nueva\":\"nueva123456\"}".formatted(CLAVE))
                .andExpect(status().isNoContent());

        Cookie jefe = cliente.login(JEFE, CLAVE);
        cliente.enviar(jefe, put("/api/usuarios/{id}/nombre", id), "{\"nombre\":\"Renombrado\",\"version\":%d}"
                .formatted(version(id))).andExpect(status().isOk());
        cliente.enviar(jefe, put("/api/usuarios/{id}/rol", id), "{\"rol\":\"DUENIO\",\"version\":%d}"
                .formatted(version(id))).andExpect(status().isOk());
        cliente.enviar(jefe, put("/api/usuarios/{id}/password", id), "{\"password\":\"otra1234567\",\"version\":%d}"
                .formatted(version(id))).andExpect(status().isOk());
        cliente.enviar(jefe, post("/api/usuarios/{id}/desactivar", id), "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
    }

    private long usuario(String nombre, String email, Rol rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(CLAVE));
        u.setRol(rol);
        return usuarios.save(u).getId();
    }

    private long version(long id) {
        return jdbc.queryForObject("SELECT version FROM usuario WHERE id = ?", Long.class, id);
    }

    private long contar(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
