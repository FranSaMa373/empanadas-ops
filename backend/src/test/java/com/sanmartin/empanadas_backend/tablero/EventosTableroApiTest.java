package com.sanmartin.empanadas_backend.tablero;

import com.jayway.jsonpath.JsonPath;
import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.pedidos.PedidoCambiado;
import com.sanmartin.empanadas_backend.tablero.ClienteTablero.Suscripcion;
import com.sanmartin.empanadas_backend.tablero.internal.RegistroEmisores;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The live board stream (S2) over a real HTTP connection: the session comes from a real login, the
 * orders change through the API (MockMvc, same application), and the stream is read line by line.
 * The heartbeat is short here so a closed client is noticed fast; at most 2 streams per user and 2 in total.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.tablero.latido=200ms",
        "app.tablero.maximo-por-usuario=2",
        "app.tablero.maximo-total=2"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EventosTableroApiTest {

    static final String DUENIO_EMAIL = "duenio@tablero.test";
    static final String EMPLEADO_EMAIL = "empleado@tablero.test";
    static final String PASSWORD = "una-clave-de-prueba";
    static final String EVENTOS = ClienteTablero.EVENTOS;
    static final Duration ESPERA = ClienteTablero.ESPERA;

    @LocalServerPort int puerto;
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;
    @Autowired RegistroEmisores registro;
    @Autowired ApplicationEventPublisher eventos;
    @Autowired TransactionTemplate transacciones;

    final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    final RequestPostProcessor empleado = user(EMPLEADO_EMAIL).roles("EMPLEADO");
    final List<Suscripcion> abiertas = new ArrayList<>();
    long productoId;

    @BeforeEach
    void preparar() throws Exception {
        limpiar();
        usuario("Dueño", DUENIO_EMAIL, Rol.DUENIO);
        usuario("Ana", EMPLEADO_EMAIL, Rol.EMPLEADO);
        preciarComun(220_000L);
        productoId = leer(enviar(duenio, post("/api/productos"), "{\"nombre\":\"Carne\"}", null)
                .andExpect(status().isCreated()), "$.id");
    }

    @AfterEach
    void limpiar() {
        abiertas.forEach(Suscripcion::close);
        abiertas.clear();
        await().atMost(ESPERA).until(() -> registro.conectados() == 0);
        jdbc.update("DELETE FROM pedido");
        jdbc.update("DELETE FROM pedido_numero_dia");
        jdbc.update("DELETE FROM movimiento_stock");
        jdbc.update("DELETE FROM saldo_stock");
        jdbc.update("DELETE FROM producto_tarifa");
        jdbc.update("UPDATE tarifa SET precio_unidad = NULL, nombre = 'Común', activo = true, version = 0");
        jdbc.update("DELETE FROM receta_ingrediente");
        jdbc.update("DELETE FROM receta");
        jdbc.update("DELETE FROM producto");
        jdbc.update("DELETE FROM spring_session");
        for (String email : List.of(DUENIO_EMAIL, EMPLEADO_EMAIL)) {
            usuarios.findByEmail(email).ifPresent(usuarios::delete);
        }
    }

    // ---------- security and headers ----------

    @Test
    void sin_sesion_responde_401_y_no_abre_nada() throws Exception {
        HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri(EVENTOS))
                .header("Accept", "text/event-stream").GET().build(), HttpResponse.BodyHandlers.ofString());

        assertThat(r.statusCode()).isEqualTo(401);
        assertThat(r.body()).contains("Necesitás iniciar sesión");
        assertThat(registro.conectados()).isZero();
    }

    @Test
    void abre_el_stream_con_reintento_y_cabeceras_para_proxies_y_manda_latidos() throws Exception {
        Suscripcion s = suscribir(EMPLEADO_EMAIL);

        assertThat(s.respuesta.statusCode()).isEqualTo(200);
        assertThat(s.respuesta.headers().firstValue("Content-Type")).hasValueSatisfying(
                v -> assertThat(v).startsWith("text/event-stream"));
        assertThat(s.respuesta.headers().firstValue("Cache-Control")).hasValueSatisfying(
                v -> assertThat(v).contains("no-store"));
        assertThat(s.respuesta.headers().firstValue("X-Accel-Buffering")).hasValue("no");
        assertThat(s.primero).isEqualTo(":conectado\nretry:3000");
        assertThat(s.latido.await(ESPERA.toMillis(), TimeUnit.MILLISECONDS)).as("heartbeat").isTrue();
        assertThat(registro.conectados()).isEqualTo(1);
    }

    // ---------- events ----------

    @Test
    void empleado_recibe_cada_cambio_del_pedido_con_el_origen_que_lo_hizo() throws Exception {
        Suscripcion s = suscribir(EMPLEADO_EMAIL);

        ResultActions tomado = enviar(duenio, post("/api/pedidos"), pedidoMostrador(), "pestania-1")
                .andExpect(status().isCreated());
        long id = leer(tomado, "$.id");
        long numero = leer(tomado, "$.numero");
        assertThat(s.siguienteEvento()).isEqualTo(evento("TOMADO", id, numero, "TOMADO", "\"pestania-1\""));

        accion(empleado, id, "impreso", null).andExpect(status().isOk());
        assertThat(s.siguienteEvento()).isEqualTo(evento("IMPRESO", id, numero, "EN_PREPARACION", "null"));

        accion(empleado, id, "listo", "pestania-2").andExpect(status().isOk());
        assertThat(s.siguienteEvento()).isEqualTo(evento("ESTADO_CAMBIADO", id, numero, "PARA_RETIRAR", "\"pestania-2\""));

        accion(empleado, id, "volver", "pestania-2").andExpect(status().isOk());
        assertThat(s.siguienteEvento()).isEqualTo(evento("ESTADO_CAMBIADO", id, numero, "EN_PREPARACION", "\"pestania-2\""));

        enviar(empleado, post("/api/pedidos/{id}/cobrar", id), "{\"medio\":\"EFECTIVO\"}", "pestania-3")
                .andExpect(status().isOk());
        assertThat(s.siguienteEvento()).isEqualTo(evento("COBRADO", id, numero, "EN_PREPARACION", "\"pestania-3\""));

        accion(empleado, id, "anular-cobro", "pestania-3").andExpect(status().isOk());
        assertThat(s.siguienteEvento()).isEqualTo(evento("COBRO_ANULADO", id, numero, "EN_PREPARACION", "\"pestania-3\""));

        accion(empleado, id, "cancelar", "pestania-3").andExpect(status().isOk());
        assertThat(s.siguienteEvento()).isEqualTo(evento("CANCELADO", id, numero, "CANCELADO", "\"pestania-3\""));
    }

    @Test
    void un_origen_que_no_es_un_identificador_simple_llega_como_null() throws Exception {
        Suscripcion s = suscribir(DUENIO_EMAIL);

        ResultActions tomado = enviar(duenio, post("/api/pedidos"), pedidoMostrador(), "x".repeat(65))
                .andExpect(status().isCreated());
        long id = leer(tomado, "$.id");
        long numero = leer(tomado, "$.numero");
        assertThat(s.siguienteEvento()).isEqualTo(evento("TOMADO", id, numero, "TOMADO", "null"));

        accion(duenio, id, "impreso", "con espacio").andExpect(status().isOk());
        assertThat(s.siguienteEvento()).isEqualTo(evento("IMPRESO", id, numero, "EN_PREPARACION", "null"));
    }

    @Test
    void lo_rechazado_lo_repetido_y_lo_revertido_no_se_emite() throws Exception {
        long publicaciones = jdbc.queryForObject("SELECT count(*) FROM event_publication", Long.class);
        Suscripcion s = suscribir(DUENIO_EMAIL);
        ResultActions tomado = enviar(duenio, post("/api/pedidos"), pedidoMostrador(), "a")
                .andExpect(status().isCreated());
        long id = leer(tomado, "$.id");
        long numero = leer(tomado, "$.numero");
        assertThat(s.siguienteEvento()).isEqualTo(evento("TOMADO", id, numero, "TOMADO", "\"a\""));

        // A rejected move (409) rolls back: nothing is sent.
        accion(duenio, id, "listo", "b").andExpect(status().isConflict());
        // The same Idempotency-Key twice runs the command once: one event.
        String clave = UUID.randomUUID().toString();
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/pedidos/{id}/impreso", id).with(duenio).with(csrf())
                    .header("Idempotency-Key", clave).header("X-Origen", "c")).andExpect(status().isOk());
        }
        // An event published in a transaction that rolls back is never delivered.
        transacciones.executeWithoutResult(tx -> {
            eventos.publishEvent(new PedidoCambiado(PedidoCambiado.Tipo.CANCELADO, id, (int) numero, "CANCELADO", "d"));
            tx.setRollbackOnly();
        });
        accion(duenio, id, "cancelar", "e").andExpect(status().isOk());

        // Events of one stream keep their order, so the next ones prove nothing came in between.
        assertThat(s.siguienteEvento()).isEqualTo(evento("IMPRESO", id, numero, "EN_PREPARACION", "\"c\""));
        assertThat(s.siguienteEvento()).isEqualTo(evento("CANCELADO", id, numero, "CANCELADO", "\"e\""));
        // Live notifications are not stored in Modulith's publication registry.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM event_publication", Long.class)).isEqualTo(publicaciones);
    }

    // ---------- cleanup and bounds ----------

    @Test
    void el_emisor_se_quita_cuando_el_cliente_se_desconecta() throws Exception {
        Suscripcion primera = suscribir(DUENIO_EMAIL);
        Suscripcion segunda = suscribir(EMPLEADO_EMAIL);
        assertThat(registro.conectados()).isEqualTo(2);

        primera.close();
        await().atMost(ESPERA).until(() -> registro.conectados() == 1);

        // The one still connected keeps receiving.
        long id = leer(enviar(duenio, post("/api/pedidos"), pedidoMostrador(), null)
                .andExpect(status().isCreated()), "$.id");
        assertThat(segunda.siguienteEvento()).contains("\"pedidoId\":" + id);

        segunda.close();
        await().atMost(ESPERA).until(() -> registro.conectados() == 0);
    }

    @Test
    void un_usuario_con_demasiados_streams_cierra_el_mas_viejo() throws Exception {
        Suscripcion vieja = suscribir(EMPLEADO_EMAIL);
        Suscripcion otra = suscribir(EMPLEADO_EMAIL);
        Suscripcion nueva = suscribir(EMPLEADO_EMAIL);

        assertThat(vieja.termino()).as("oldest stream ended").isTrue();
        assertThat(registro.conectados()).isEqualTo(2);
        long id = leer(enviar(duenio, post("/api/pedidos"), pedidoMostrador(), null)
                .andExpect(status().isCreated()), "$.id");
        assertThat(otra.siguienteEvento()).contains("\"pedidoId\":" + id);
        assertThat(nueva.siguienteEvento()).contains("\"pedidoId\":" + id);
    }

    @Test
    void pasado_el_total_responde_503_con_problem_detail_y_al_cerrarse_uno_se_puede_abrir_otro() throws Exception {
        Suscripcion primera = suscribir(DUENIO_EMAIL);
        Suscripcion segunda = suscribir(EMPLEADO_EMAIL);

        HttpResponse<InputStream> tercera = cliente().abrir(cliente().iniciarSesion(DUENIO_EMAIL, PASSWORD));
        assertThat(tercera.statusCode()).isEqualTo(503);
        assertThat(tercera.headers().firstValue("Content-Type")).hasValueSatisfying(
                v -> assertThat(v).startsWith("application/problem+json"));
        String cuerpo;
        try (InputStream in = tercera.body()) {
            cuerpo = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertThat(cuerpo).contains("\"status\":503")
                .contains("Demasiadas pantallas conectadas; se actualiza cada unos segundos");
        assertThat(registro.conectados()).isEqualTo(2);
        // The two open ones are untouched.
        long id = leer(enviar(duenio, post("/api/pedidos"), pedidoMostrador(), null)
                .andExpect(status().isCreated()), "$.id");
        assertThat(primera.siguienteEvento()).contains("\"pedidoId\":" + id);
        assertThat(segunda.siguienteEvento()).contains("\"pedidoId\":" + id);

        primera.close();
        await().atMost(ESPERA).until(() -> registro.conectados() == 1);
        Suscripcion otra = suscribir(DUENIO_EMAIL);
        assertThat(otra.respuesta.statusCode()).isEqualTo(200);
        assertThat(registro.conectados()).isEqualTo(2);
    }

    @Test
    void cerrar_sesion_cierra_los_streams_de_ese_usuario_y_no_los_de_otro() throws Exception {
        Suscripcion suya = suscribir(EMPLEADO_EMAIL);
        Suscripcion otra = suscribir(DUENIO_EMAIL);
        assertThat(registro.conectados(EMPLEADO_EMAIL)).isEqualTo(1);

        assertThat(cliente().cerrarSesion(suya.sesion)).isEqualTo(204);

        await().atMost(ESPERA).until(() -> registro.conectados(EMPLEADO_EMAIL) == 0);
        assertThat(suya.termino()).as("the logged-out stream ended").isTrue();
        assertThat(registro.conectados()).isEqualTo(1);
        long id = leer(enviar(duenio, post("/api/pedidos"), pedidoMostrador(), null)
                .andExpect(status().isCreated()), "$.id");
        assertThat(otra.siguienteEvento()).contains("\"pedidoId\":" + id);
        // Its session is gone: reconnecting is a 401.
        assertThat(cliente().abrir(suya.sesion).statusCode()).isEqualTo(401);
    }

    @Test
    void desactivar_a_un_usuario_cierra_sus_streams_y_no_los_de_otro() throws Exception {
        Suscripcion suya = suscribir(EMPLEADO_EMAIL);
        Suscripcion otra = suscribir(DUENIO_EMAIL);
        long empleadoId = usuarios.findByEmail(EMPLEADO_EMAIL).orElseThrow().getId();

        enviar(duenio, post("/api/usuarios/{id}/desactivar", empleadoId), "", null).andExpect(status().isOk());

        await().atMost(ESPERA).until(() -> registro.conectados(EMPLEADO_EMAIL) == 0);
        assertThat(suya.termino()).as("the deactivated user's stream ended").isTrue();
        assertThat(registro.conectados(DUENIO_EMAIL)).isEqualTo(1);
        // Its session is gone too: reconnecting is a 401.
        assertThat(cliente().abrir(suya.sesion).statusCode()).isEqualTo(401);
        assertThat(otra.termino()).isFalse();
    }

    @Test
    void un_cliente_que_no_lee_no_demora_a_los_demas_y_se_cierra_solo() throws Exception {
        ClienteTablero.Sesion sesionLenta = cliente().iniciarSesion(EMPLEADO_EMAIL, PASSWORD);
        try (Socket lento = new Socket()) {
            // A tiny receive window and nobody reading: the server's writes to it block soon.
            lento.setReceiveBufferSize(1024);
            lento.connect(new InetSocketAddress("localhost", puerto));
            lento.getOutputStream().write(("GET " + EVENTOS + " HTTP/1.1\r\nHost: localhost:" + puerto
                    + "\r\nAccept: text/event-stream\r\nCookie: SESSION=" + sesionLenta.cookie() + "\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            lento.getOutputStream().flush();
            await().atMost(ESPERA).until(() -> registro.conectados(EMPLEADO_EMAIL) == 1);
            Suscripcion normal = suscribir(DUENIO_EMAIL);

            // 200 big events (~64 KB each, ~13 MB): far more than the socket buffers of the slow one hold.
            String relleno = "x".repeat(64 * 1024);
            int total = 200;
            long desde = System.nanoTime();
            transacciones.executeWithoutResult(tx -> {
                for (int i = 1; i <= total; i++) {
                    eventos.publishEvent(new PedidoCambiado(PedidoCambiado.Tipo.TOMADO, (long) i, i, "TOMADO", relleno));
                }
            });

            for (int i = 1; i <= total; i++) {
                assertThat(normal.siguienteEvento()).as("event %d", i).contains("\"pedidoId\":" + i + ",");
            }
            assertThat(Duration.ofNanos(System.nanoTime() - desde)).isLessThan(ESPERA);
            // The slow one was closed and left the registry; the normal one stays.
            await().atMost(ESPERA).until(() -> registro.conectados(EMPLEADO_EMAIL) == 0);
            assertThat(registro.conectados(DUENIO_EMAIL)).isEqualTo(1);
        }
    }

    // ---------- helpers ----------

    static String evento(String tipo, long id, long numero, String estado, String origenJson) {
        return "event:pedido\ndata:{\"tipo\":\"%s\",\"pedidoId\":%d,\"numeroDelDia\":%d,\"estado\":\"%s\",\"origen\":%s}"
                .formatted(tipo, id, numero, estado, origenJson);
    }

    String pedidoMostrador() {
        return "{\"lineas\":[{\"productoId\":%d,\"horno\":2,\"frita\":0}],\"retiraA\":null,\"nombre\":null}"
                .formatted(productoId);
    }

    URI uri(String path) {
        return URI.create("http://localhost:" + puerto + path);
    }

    private void usuario(String nombre, String email, Rol rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(PASSWORD));
        u.setRol(rol);
        usuarios.save(u);
    }

    void preciarComun(long precio) throws Exception {
        ResultActions tarifas = mvc.perform(get("/api/catalogo/tarifas").with(duenio));
        long id = leer(tarifas, "$[0].id");
        long version = leer(tarifas, "$[0].version");
        enviar(duenio, put("/api/catalogo/tarifas/{id}", id),
                "{\"nombre\":\"Común\",\"precioUnidad\":%d,\"version\":%d}".formatted(precio, version), null)
                .andExpect(status().isOk());
    }

    static long leer(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    ResultActions accion(RequestPostProcessor quien, long id, String accion, String origen) throws Exception {
        return enviar(quien, post("/api/pedidos/{id}/" + accion, id), "", origen);
    }

    ResultActions enviar(RequestPostProcessor quien, MockHttpServletRequestBuilder request, String json,
                         String origen) throws Exception {
        request.with(quien).with(csrf()).header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content(json);
        if (origen != null) {
            request.header("X-Origen", origen);
        }
        return mvc.perform(request);
    }

    /** Real double-submit CSRF (see AbastecimientoApiTest). */
    RequestPostProcessor csrf() {
        return request -> {
            try {
                Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
                assertThat(xsrf).as("XSRF-TOKEN cookie").isNotNull();
                request.setCookies(xsrf);
                request.addHeader("X-XSRF-TOKEN", xsrf.getValue());
                return request;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }

    Suscripcion suscribir(String email) throws Exception {
        Suscripcion s = cliente().suscribir(email, PASSWORD);
        abiertas.add(s);
        return s;
    }

    ClienteTablero cliente() {
        return new ClienteTablero(puerto);
    }
}
