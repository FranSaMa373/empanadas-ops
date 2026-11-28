package com.sanmartin.empanadas_backend.pedidos;

import com.jayway.jsonpath.JsonPath;
import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** What the order and cash close API tests share: users, a clock at 20:02 of 20/11/2026, catalog and stock data. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, RelojDePrueba.class})
abstract class PedidosApiSoporte {

    static final String DUENIO_EMAIL = "duenio@pedidos.test";
    static final String EMPLEADO_EMAIL = "empleado@pedidos.test";
    static final String PEDIDOS = "/api/pedidos";
    static final LocalDateTime AHORA = LocalDateTime.of(2026, 11, 20, 20, 2);
    static final long PRECIO_UNIDAD = 220_000L;

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired RelojDePrueba.Reloj reloj;

    final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    final RequestPostProcessor empleado = user(EMPLEADO_EMAIL).roles("EMPLEADO");

    @BeforeEach
    void prepararBase() throws Exception {
        limpiar();
        reloj.poner(AHORA);
        usuario("Dueño", DUENIO_EMAIL, Rol.DUENIO);
        usuario("Ana", EMPLEADO_EMAIL, Rol.EMPLEADO);
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM cierre_caja");
        jdbc.update("DELETE FROM pedido");
        jdbc.update("DELETE FROM pedido_numero_dia");
        jornadaPorDefecto(jdbc);
        jdbc.update("DELETE FROM movimiento_stock");
        jdbc.update("DELETE FROM saldo_stock");
        jdbc.update("DELETE FROM combo_tarifa");
        jdbc.update("DELETE FROM combo");
        jdbc.update("DELETE FROM producto_tarifa");
        jdbc.update("DELETE FROM tarifa WHERE NOT comun");
        jdbc.update("UPDATE tarifa SET precio_unidad = NULL, nombre = 'Común', activo = true, version = 0");
        jdbc.update("DELETE FROM receta_ingrediente");
        jdbc.update("DELETE FROM receta");
        jdbc.update("DELETE FROM producto");
        jdbc.update("DELETE FROM compra_item");
        jdbc.update("DELETE FROM compra");
        jdbc.update("DELETE FROM insumo");
        for (String email : List.of(DUENIO_EMAIL, EMPLEADO_EMAIL)) {
            usuarios.findByEmail(email).ifPresent(usuarios::delete);
        }
    }

    /** The week V20 seeds on a fresh database: every day 19:00–23:00 (other test classes rely on it). */
    static void jornadaPorDefecto(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM jornada_intervalo");
        jdbc.update("INSERT INTO jornada_intervalo (dia, desde, hasta) SELECT d, '19:00', '23:00' FROM generate_series(1, 7) d");
    }

    long intervalosGuardados() {
        return jdbc.queryForObject("SELECT count(*) FROM jornada_intervalo", Long.class);
    }

    private void usuario(String nombre, String email, Rol rol) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setEmail(email);
        u.setPasswordHash("unused");
        u.setRol(rol);
        usuarios.save(u);
    }

    // ---------- http ----------

    static RequestPostProcessor nuevaClave() {
        return request -> {
            request.addHeader("Idempotency-Key", UUID.randomUUID().toString());
            return request;
        };
    }

    /** Real double-submit CSRF (see AbastecimientoApiTest). */
    RequestPostProcessor csrf() {
        return request -> {
            try {
                Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
                assertThat(xsrf).as("XSRF-TOKEN cookie").isNotNull();
                Cookie[] previas = request.getCookies() == null ? new Cookie[0] : request.getCookies();
                Cookie[] todas = java.util.Arrays.copyOf(previas, previas.length + 1);
                todas[previas.length] = xsrf;
                request.setCookies(todas);
                request.addHeader("X-XSRF-TOKEN", xsrf.getValue());
                return request;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }

    static long leer(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    ResultActions enviar(RequestPostProcessor quien, MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(request.with(quien).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions enviar(MockHttpServletRequestBuilder request, String json) throws Exception {
        return enviar(duenio, request, json);
    }

    ResultActions consultar(RequestPostProcessor quien, String url, Object... vars) throws Exception {
        return mvc.perform(get(url, vars).with(quien));
    }

    ResultActions consultar(String url, Object... vars) throws Exception {
        return consultar(duenio, url, vars);
    }

    // ---------- catalog, products and stock ----------

    void preciarComun(long precio) throws Exception {
        long id = leer(consultar("/api/catalogo/tarifas"), "$[0].id");
        long version = leer(consultar("/api/catalogo/tarifas"), "$[0].version");
        enviar(put("/api/catalogo/tarifas/{id}", id),
                "{\"nombre\":\"Común\",\"precioUnidad\":%d,\"version\":%d}".formatted(precio, version))
                .andExpect(status().isOk());
    }

    long comunId() throws Exception {
        return leer(consultar("/api/catalogo/tarifas"), "$[0].id");
    }

    long crearCombo(String nombre, int cantidad, long precio, long tarifaId) throws Exception {
        return leer(enviar(post("/api/catalogo/combos"), "{\"nombre\":\"%s\",\"cantidad\":%d,\"precio\":%d,\"tarifaIds\":[%d]}"
                .formatted(nombre, cantidad, precio, tarifaId)).andExpect(status().isCreated()), "$.id");
    }

    long crearProducto(String nombre) throws Exception {
        return leer(enviar(post("/api/productos"), "{\"nombre\":\"%s\"}".formatted(nombre))
                .andExpect(status().isCreated()), "$.id");
    }

    void desactivarProducto(long id) throws Exception {
        enviar(post("/api/productos/{id}/desactivar", id), "").andExpect(status().is2xxSuccessful());
    }

    long crearInsumo(String nombre, String unidadBase) throws Exception {
        return leer(enviar(post("/api/insumos"), "{\"nombre\":\"%s\",\"unidadBase\":\"%s\"}".formatted(nombre, unidadBase))
                .andExpect(status().isCreated()), "$.id");
    }

    void cargarStock(String tipo, long itemId, String contado) throws Exception {
        enviar(put("/api/stock/{tipo}/{id}", tipo, itemId), "{\"contado\":%s,\"visto\":0}".formatted(contado))
                .andExpect(status().isOk());
    }

    void definirReceta(long productoId, String... ingredientes) throws Exception {
        long version = leer(consultar("/api/productos/{id}", productoId), "$.version");
        enviar(put("/api/productos/{id}/receta", productoId), "{\"rinde\":1,\"version\":%d,\"ingredientes\":[%s]}"
                .formatted(version, String.join(",", ingredientes)))
                .andExpect(status().isOk());
    }

    static String ing(long insumoId, String cantidad) {
        return "{\"insumoId\":%d,\"cantidad\":%s}".formatted(insumoId, cantidad);
    }

    ResultActions saldoProducto(long productoId) throws Exception {
        return mvc.perform(get("/api/stock/saldos").param("tipo", "PRODUCTO").param("ids", String.valueOf(productoId))
                .with(duenio)).andExpect(status().isOk());
    }

    long movimientos() {
        return jdbc.queryForObject("SELECT count(*) FROM movimiento_stock", Long.class);
    }

    // ---------- orders ----------

    static String linea(long productoId, int horno, int frita) {
        return "{\"productoId\":%d,\"horno\":%d,\"frita\":%d}".formatted(productoId, horno, frita);
    }

    /** @param retiraA "20:30" or null (Mostrador) */
    ResultActions crearPedido(RequestPostProcessor quien, String retiraA, String nombre, Boolean usarCombos,
                              String... lineas) throws Exception {
        String hora = retiraA == null ? "null" : "\"" + retiraA + "\"";
        String quienEs = nombre == null ? "null" : "\"" + nombre + "\"";
        String combos = usarCombos == null ? "" : ",\"usarCombos\":" + usarCombos;
        return enviar(quien, post(PEDIDOS), "{\"lineas\":[%s],\"retiraA\":%s,\"nombre\":%s%s}"
                .formatted(String.join(",", lineas), hora, quienEs, combos));
    }

    long pedido(String retiraA, String nombre, String... lineas) throws Exception {
        return leer(crearPedido(duenio, retiraA, nombre, null, lineas).andExpect(status().isCreated()), "$.id");
    }

    ResultActions accion(RequestPostProcessor quien, long pedidoId, String accion) throws Exception {
        return enviar(quien, post(PEDIDOS + "/{id}/" + accion, pedidoId), "");
    }

    ResultActions accion(long pedidoId, String accion) throws Exception {
        return accion(duenio, pedidoId, accion);
    }

    ResultActions cobrar(RequestPostProcessor quien, long pedidoId, String medio) throws Exception {
        return enviar(quien, post(PEDIDOS + "/{id}/cobrar", pedidoId), "{\"medio\":\"%s\"}".formatted(medio));
    }

    long pedidosGuardados() {
        return jdbc.queryForObject("SELECT count(*) FROM pedido", Long.class);
    }
}
