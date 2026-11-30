package com.sanmartin.empanadas_backend.tablero;

import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.tablero.ClienteTablero.Suscripcion;
import com.sanmartin.empanadas_backend.tablero.internal.RegistroEmisores;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** The stream's maximum life ({@code app.tablero.duracion}), short here: it ends by itself and leaves the registry. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "app.tablero.duracion=500ms")
@Import(TestcontainersConfiguration.class)
class DuracionTableroApiTest {

    static final String EMAIL = "duracion@tablero.test";
    static final String PASSWORD = "una-clave-de-prueba";

    @LocalServerPort int puerto;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistroEmisores registro;

    Suscripcion abierta;

    @BeforeEach
    void preparar() {
        limpiar();
        Usuario u = new Usuario();
        u.setNombre("Duración");
        u.setEmail(EMAIL);
        u.setPasswordHash(passwordEncoder.encode(PASSWORD));
        u.setRol(Rol.EMPLEADO);
        usuarios.save(u);
    }

    @AfterEach
    void limpiar() {
        if (abierta != null) {
            abierta.close();
        }
        await().atMost(ClienteTablero.ESPERA).until(() -> registro.conectados() == 0);
        jdbc.update("DELETE FROM spring_session");
        usuarios.findByEmail(EMAIL).ifPresent(usuarios::delete);
    }

    @Test
    void el_stream_termina_solo_al_vencer_y_sale_del_registro() throws Exception {
        abierta = new ClienteTablero(puerto).suscribir(EMAIL, PASSWORD);
        assertThat(abierta.respuesta.statusCode()).isEqualTo(200);

        assertThat(abierta.termino()).as("the client sees the stream end").isTrue();
        await().atMost(ClienteTablero.ESPERA).until(() -> registro.conectados() == 0);
        assertThat(registro.conectados(EMAIL)).isZero();
    }
}
