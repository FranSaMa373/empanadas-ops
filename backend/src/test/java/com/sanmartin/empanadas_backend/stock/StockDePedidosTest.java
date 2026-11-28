package com.sanmartin.empanadas_backend.stock;

import com.jayway.jsonpath.JsonPath;
import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.usuarios.Rol;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * S3 and D2: the public port the orders module uses. Called like the orders module will (the
 * {@link StockDePedidos} bean); every effect is read back through /api/stock, like StockApiTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StockDePedidosTest {

    private static final String DUENIO_EMAIL = "duenio@pedidos-stock.test";
    private static final long PEDIDO = 900L;

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired StockDePedidos stock;

    private final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    private Long usuarioId;

    @BeforeEach
    void setUp() {
        limpiar();
        Usuario u = new Usuario();
        u.setNombre("Dueño");
        u.setEmail(DUENIO_EMAIL);
        u.setPasswordHash("unused");
        u.setRol(Rol.DUENIO);
        usuarioId = usuarios.save(u).getId();
    }

    @AfterEach
    void alTerminar() {
        try {
            List<String> descuadres = jdbc.queryForList("""
                    SELECT s.tipo_item || ' ' || s.item_id
                    FROM saldo_stock s
                    LEFT JOIN movimiento_stock m ON m.tipo_item = s.tipo_item AND m.item_id = s.item_id
                    GROUP BY s.tipo_item, s.item_id, s.cantidad
                    HAVING s.cantidad <> coalesce(sum(m.cantidad), 0)
                    """, String.class);
            assertThat(descuadres).as("items whose movements do not add up to their balance").isEmpty();
        } finally {
            limpiar();
        }
    }

    private void limpiar() {
        jdbc.update("DELETE FROM movimiento_stock");
        jdbc.update("DELETE FROM saldo_stock");
        jdbc.update("DELETE FROM receta_ingrediente");
        jdbc.update("DELETE FROM receta");
        jdbc.update("DELETE FROM producto");
        jdbc.update("DELETE FROM compra_item");
        jdbc.update("DELETE FROM compra");
        jdbc.update("DELETE FROM insumo");
        usuarios.findByEmail(DUENIO_EMAIL).ifPresent(usuarios::delete);
    }

    // ---------- helpers (the same REST calls as StockApiTest) ----------

    private static RequestPostProcessor nuevaClave() {
        return request -> {
            request.addHeader("Idempotency-Key", UUID.randomUUID().toString());
            return request;
        };
    }

    private RequestPostProcessor csrf() {
        return request -> {
            try {
                Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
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

    private static long leerLong(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    private ResultActions json(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(duenio).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long crearInsumo(String nombre, String unidadBase) throws Exception {
        return leerLong(json(post("/api/insumos"), "{\"nombre\":\"%s\",\"unidadBase\":\"%s\"}".formatted(nombre, unidadBase))
                .andExpect(status().isCreated()), "$.id");
    }

    private void cargarStock(String tipo, long itemId, String contado) throws Exception {
        json(put("/api/stock/{tipo}/{id}", tipo, itemId), "{\"contado\":%s,\"visto\":0}".formatted(contado))
                .andExpect(status().isOk());
    }

    private long crearProducto(String nombre) throws Exception {
        return leerLong(json(post("/api/productos"), "{\"nombre\":\"%s\"}".formatted(nombre))
                .andExpect(status().isCreated()), "$.id");
    }

    private void definirReceta(long productoId, int rinde, String... ingredientes) throws Exception {
        long version = leerLong(mvc.perform(get("/api/productos/{id}", productoId).with(duenio)), "$.version");
        json(put("/api/productos/{id}/receta", productoId), "{\"rinde\":%d,\"version\":%d,\"ingredientes\":[%s]}"
                .formatted(rinde, version, String.join(",", ingredientes)))
                .andExpect(status().isOk());
    }

    private static String ing(long insumoId, String cantidad) {
        return "{\"insumoId\":%d,\"cantidad\":%s}".formatted(insumoId, cantidad);
    }

    private void comprar(long insumoId, String cantidad, String unidad, long costoCentavos) throws Exception {
        json(post("/api/compras"), """
                {"fecha":"%s","proveedor":"Mayorista","items":[
                  {"insumoId":%d,"cantidad":%s,"unidad":"%s","costoCentavos":%d}]}
                """.formatted(java.time.LocalDate.now(java.time.ZoneId.of("America/Argentina/Buenos_Aires")),
                insumoId, cantidad, unidad, costoCentavos))
                .andExpect(status().isCreated());
    }

    private long compras() {
        return jdbc.queryForObject("SELECT count(*) FROM compra", Long.class);
    }

    private ResultActions saldoDe(String tipo, long itemId) throws Exception {
        return mvc.perform(get("/api/stock/saldos").param("tipo", tipo).param("ids", String.valueOf(itemId)).with(duenio))
                .andExpect(status().isOk());
    }

    private ResultActions movimientosDe(String tipo, long itemId) throws Exception {
        return mvc.perform(get("/api/stock/movimientos").param("tipo", tipo).param("itemId", String.valueOf(itemId))
                .with(duenio)).andExpect(status().isOk());
    }

    private String todo() throws Exception {
        StringBuilder s = new StringBuilder();
        for (String tipo : List.of("INSUMO", "PRODUCTO")) {
            s.append(mvc.perform(get("/api/stock/saldos").param("tipo", tipo).with(duenio)).andReturn().getResponse().getContentAsString());
            s.append(mvc.perform(get("/api/stock/movimientos").param("tipo", tipo).param("tamanio", "100").with(duenio))
                    .andReturn().getResponse().getContentAsString());
        }
        return s.toString();
    }

    private static List<CantidadProductoPedido> lineas(Object... productoYCantidad) {
        List<CantidadProductoPedido> lineas = new ArrayList<>();
        for (int i = 0; i < productoYCantidad.length; i += 2) {
            lineas.add(new CantidadProductoPedido((Long) productoYCantidad[i], (Integer) productoYCantidad[i + 1]));
        }
        return lineas;
    }

    /** Carne with recipe (100 g of Queso and 1 tapa per empanada) and {@code stockCarne} empanadas. */
    private record Escenario(long carne, long queso, long tapas) { }

    private Escenario carne(String stockCarne, String stockQueso, String stockTapas) throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        if (!stockQueso.equals("0")) cargarStock("insumos", queso, stockQueso);
        if (!stockTapas.equals("0")) cargarStock("insumos", tapas, stockTapas);
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"), ing(tapas, "1"));
        if (!stockCarne.equals("0")) cargarStock("productos", carne, stockCarne);
        return new Escenario(carne, queso, tapas);
    }

    // ---------- saldosDeProductos (S1) ----------

    @Test
    void los_saldos_de_productos_traen_uno_por_id_y_0_si_nunca_se_movio() throws Exception {
        Escenario e = carne("10", "1000", "20");
        long pollo = crearProducto("Pollo");
        stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 3), usuarioId);

        assertThat(stock.saldosDeProductos(java.util.Set.of(e.carne(), pollo)))
                .containsOnlyKeys(e.carne(), pollo)
                .hasEntrySatisfying(e.carne(), c -> assertThat(c).isEqualByComparingTo("7"))
                .hasEntrySatisfying(pollo, c -> assertThat(c).isEqualByComparingTo("0"));
        assertThat(stock.saldosDeProductos(java.util.Set.of())).isEmpty();
    }

    // ---------- descontarPedido ----------

    @Test
    void con_stock_suficiente_solo_egresa_lo_del_pedido() throws Exception {
        Escenario e = carne("10", "1000", "20");

        ResultadoPedidoStock r = stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 3), usuarioId);

        assertThat(r.yaDescontado()).isFalse();
        assertThat(r.avisos()).isEmpty();
        assertThat(r.conAvisos()).isFalse();
        assertThat(r.productos()).hasSize(1);
        StockProductoPedido p = r.productos().getFirst();
        assertThat(p.productoId()).isEqualTo(e.carne());
        assertThat(p.producto()).isEqualTo("Carne");
        assertThat(p.egresadas()).isEqualByComparingTo("3");
        assertThat(p.producidas()).isEqualByComparingTo("0");
        assertThat(p.sinReceta()).isFalse();
        assertThat(p.insumosFaltantes()).isEmpty();

        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(7.0));
        movimientosDe("PRODUCTO", e.carne())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("PEDIDO"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-3.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(7.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Pedido N° 37"))
                .andExpect(jsonPath("$.contenido[0].usuario").value("Dueño"));
        // The supplies are not touched when the stock covers the order.
        saldoDe("INSUMO", e.queso()).andExpect(jsonPath("$[0].cantidad").value(1000.0));
        movimientosDe("INSUMO", e.queso()).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void con_faltante_produce_la_diferencia_gastando_insumos_y_egresa_todo() throws Exception {
        Escenario e = carne("2", "1000", "20");

        ResultadoPedidoStock r = stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 5), usuarioId);

        assertThat(r.avisos()).isEmpty();
        StockProductoPedido p = r.productos().getFirst();
        assertThat(p.egresadas()).isEqualByComparingTo("5");
        assertThat(p.producidas()).isEqualByComparingTo("3");
        assertThat(p.insumosFaltantes()).isEmpty();

        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(0.0));
        ResultActions movs = movimientosDe("PRODUCTO", e.carne())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[0].origen").value("PEDIDO"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-5.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(0.0))
                .andExpect(jsonPath("$.contenido[1].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[1].origen").value("PRODUCCION_PEDIDO"))
                .andExpect(jsonPath("$.contenido[1].cantidad").value(3.0))
                .andExpect(jsonPath("$.contenido[1].saldo").value(5.0))
                .andExpect(jsonPath("$.contenido[1].motivo").value("Pedido N° 37"));
        long lote = leerLong(movs, "$.contenido[1].id");

        saldoDe("INSUMO", e.queso()).andExpect(jsonPath("$[0].cantidad").value(700.0));
        movimientosDe("INSUMO", e.queso())
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("CONSUMO_PRODUCCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-300.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].loteId").value(lote))
                .andExpect(jsonPath("$.contenido[0].motivo").value("3 × Carne"));
        saldoDe("INSUMO", e.tapas()).andExpect(jsonPath("$[0].cantidad").value(17.0));
    }

    @Test
    void un_insumo_que_no_alcanza_se_agrega_al_ultimo_precio_y_se_consume_entero_sin_compra() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        comprar(queso, "100", "GRAMO", 50_000);  // 500 centavos per gram
        comprar(tapas, "1", "UNIDAD", 10_000);   // 10000 centavos per tapa
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"), ing(tapas, "1"));
        long compras = compras();

        ResultadoPedidoStock r = stock.descontarPedido(PEDIDO, 41, lineas(carne, 3), usuarioId);

        StockProductoPedido p = r.productos().getFirst();
        assertThat(p.producidas()).isEqualByComparingTo("3");
        assertThat(p.egresadas()).isEqualByComparingTo("3");
        assertThat(p.insumosFaltantes()).hasSize(2);
        InsumoFaltantePedido q = p.insumosFaltantes().get(0);
        assertThat(q.insumoId()).isEqualTo(queso);
        assertThat(q.insumo()).isEqualTo("Queso");
        assertThat(q.unidad()).isEqualTo("g");
        assertThat(q.necesario()).isEqualByComparingTo("300");
        assertThat(q.agregado()).isEqualByComparingTo("200");
        assertThat(q.costoUnitario()).isEqualByComparingTo("500");
        InsumoFaltantePedido t = p.insumosFaltantes().get(1);
        assertThat(t.insumo()).isEqualTo("Tapas");
        assertThat(t.necesario()).isEqualByComparingTo("3");
        assertThat(t.agregado()).isEqualByComparingTo("2");
        assertThat(t.costoUnitario()).isEqualByComparingTo("10000");
        assertThat(r.avisos()).as("a supply with a last price is added silently").isEmpty();

        long lote = leerLong(movimientosDe("PRODUCTO", carne)
                .andExpect(jsonPath("$.contenido[1].origen").value("PRODUCCION_PEDIDO")), "$.contenido[1].id");
        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientosDe("INSUMO", queso)
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[*].origen", contains("CONSUMO_PRODUCCION", "AGREGADO_PEDIDO", "COMPRA")))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-300.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].saldo").value(0.0))
                .andExpect(jsonPath("$.contenido[0].loteId").value(lote))
                .andExpect(jsonPath("$.contenido[0].costoUnitario").value(nullValue()))
                .andExpect(jsonPath("$.contenido[1].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[1].cantidad").value(200.0))
                .andExpect(jsonPath("$.contenido[1].saldo").value(300.0))
                .andExpect(jsonPath("$.contenido[1].costoUnitario").value(500.0))
                .andExpect(jsonPath("$.contenido[1].loteId").value(lote))
                .andExpect(jsonPath("$.contenido[1].compraId").value(nullValue()))
                .andExpect(jsonPath("$.contenido[1].motivo").value("3 × Carne"))
                .andExpect(jsonPath("$.contenido[1].usuario").value("Dueño"));
        saldoDe("INSUMO", tapas).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientosDe("INSUMO", tapas)
                .andExpect(jsonPath("$.contenido[*].origen", contains("CONSUMO_PRODUCCION", "AGREGADO_PEDIDO", "COMPRA")))
                .andExpect(jsonPath("$.contenido[*].cantidad", contains(-3.0, 2.0, 1.0)))
                .andExpect(jsonPath("$.contenido[1].costoUnitario").value(10000.0));
        assertThat(compras()).as("no purchase is recorded").isEqualTo(compras);
    }

    @Test
    void un_insumo_sin_precio_se_agrega_igual_y_avisa() throws Exception {
        Escenario e = carne("0", "100", "0");

        ResultadoPedidoStock r = stock.descontarPedido(PEDIDO, 41, lineas(e.carne(), 3), usuarioId);

        StockProductoPedido p = r.productos().getFirst();
        assertThat(p.insumosFaltantes()).extracting(InsumoFaltantePedido::agregado)
                .usingElementComparator(java.math.BigDecimal::compareTo)
                .containsExactly(new java.math.BigDecimal("200"), new java.math.BigDecimal("3"));
        assertThat(p.insumosFaltantes()).extracting(InsumoFaltantePedido::costoUnitario).containsOnlyNulls();
        assertThat(r.avisos()).containsExactly(
                "Carne: se produjeron 3 para el pedido y se agregaron insumos sin precio (nunca se compraron): "
                        + "Queso 200 g; Tapas 3 u");

        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(0.0));
        saldoDe("INSUMO", e.queso()).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientosDe("INSUMO", e.queso())
                .andExpect(jsonPath("$.contenido[*].origen", contains("CONSUMO_PRODUCCION", "AGREGADO_PEDIDO", "AJUSTE")))
                .andExpect(jsonPath("$.contenido[*].cantidad", contains(-300.0, 200.0, 100.0)))
                .andExpect(jsonPath("$.contenido[1].costoUnitario").value(nullValue()));
        saldoDe("INSUMO", e.tapas()).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientosDe("INSUMO", e.tapas())
                .andExpect(jsonPath("$.contenido[*].origen", contains("CONSUMO_PRODUCCION", "AGREGADO_PEDIDO")))
                .andExpect(jsonPath("$.contenido[*].cantidad", contains(-3.0, 3.0)));

        // The movements screen filters the new origin and words it first ("Agregado por pedido").
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("origen", "AGREGADO_PEDIDO").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("itemId", String.valueOf(e.queso()))
                        .param("orden", "origen,asc").with(duenio))
                .andExpect(jsonPath("$.contenido[*].origen", contains("AGREGADO_PEDIDO", "AJUSTE", "CONSUMO_PRODUCCION")));
    }

    @Test
    void dos_productos_que_comparten_un_insumo_faltante_lo_agregan_cada_uno() throws Exception {
        Escenario e = carne("0", "50", "10");
        long jyq = crearProducto("Jamón y queso");
        definirReceta(jyq, 1, ing(e.queso(), "50"));

        stock.descontarPedido(PEDIDO, 7, lineas(e.carne(), 1, jyq, 2), usuarioId);

        // Carne first (lower id): 100 g needed, 50 there → +50; then Jamón y queso: 100 g needed, 0 there → +100.
        saldoDe("INSUMO", e.queso()).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientosDe("INSUMO", e.queso())
                .andExpect(jsonPath("$.contenido[*].origen", contains("CONSUMO_PRODUCCION", "AGREGADO_PEDIDO",
                        "CONSUMO_PRODUCCION", "AGREGADO_PEDIDO", "AJUSTE")))
                .andExpect(jsonPath("$.contenido[*].cantidad", contains(-100.0, 100.0, -100.0, 50.0, 50.0)));
    }

    @Test
    void un_producto_sin_receta_recibe_el_faltante_sin_insumos_y_avisa() throws Exception {
        long verdura = crearProducto("Verdura");

        ResultadoPedidoStock r = stock.descontarPedido(PEDIDO, 12, lineas(verdura, 2), usuarioId);

        StockProductoPedido p = r.productos().getFirst();
        assertThat(p.sinReceta()).isTrue();
        assertThat(p.producidas()).isEqualByComparingTo("2");
        assertThat(p.egresadas()).isEqualByComparingTo("2");
        assertThat(p.insumosFaltantes()).isEmpty();
        assertThat(r.avisos()).containsExactly(
                "Verdura no tiene receta: se sumaron 2 para el pedido sin descontar insumos");

        saldoDe("PRODUCTO", verdura).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientosDe("PRODUCTO", verdura)
                .andExpect(jsonPath("$.contenido[*].origen", contains("PEDIDO", "PRODUCCION_PEDIDO")))
                .andExpect(jsonPath("$.contenido[*].cantidad", contains(-2.0, 2.0)));
        movimientosDe("INSUMO", verdura).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void varios_productos_se_informan_por_id_y_un_producto_repetido_se_suma() throws Exception {
        Escenario e = carne("10", "1000", "20");
        long verdura = crearProducto("Verdura");

        ResultadoPedidoStock r = stock.descontarPedido(PEDIDO, 5,
                lineas(verdura, 1, e.carne(), 2, e.carne(), 1), usuarioId);

        assertThat(r.productos()).extracting(StockProductoPedido::producto).containsExactly(
                e.carne() < verdura ? "Carne" : "Verdura", e.carne() < verdura ? "Verdura" : "Carne");
        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(7.0));
        movimientosDe("PRODUCTO", e.carne()).andExpect(jsonPath("$.contenido[0].cantidad").value(-3.0));
    }

    @Test
    void datos_invalidos_se_rechazan_sin_mover_nada() throws Exception {
        Escenario e = carne("10", "1000", "20");
        String antes = todo();

        assertThatThrownBy(() -> stock.descontarPedido(PEDIDO, 1, List.of(), usuarioId))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El pedido no tiene empanadas");
        assertThatThrownBy(() -> stock.descontarPedido(PEDIDO, 1, lineas(e.carne(), 0), usuarioId))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La cantidad debe ser mayor a cero");
        assertThatThrownBy(() -> stock.descontarPedido(PEDIDO, 1, lineas(e.carne(), 2, 999_999L, 1), usuarioId))
                .isInstanceOf(NoEncontradoException.class).hasMessage("No existe el producto 999999");

        assertThat(todo()).isEqualTo(antes);
    }

    // ---------- devolverPedido (D2) ----------

    @Test
    void devolver_reingresa_lo_del_pedido_y_la_produccion_automatica_queda() throws Exception {
        Escenario e = carne("2", "1000", "20");
        stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 5), usuarioId);

        stock.devolverPedido(PEDIDO, 37, usuarioId);

        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(5.0));
        movimientosDe("PRODUCTO", e.carne())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("CANCELACION_PEDIDO"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(5.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(5.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Pedido N° 37 cancelado"))
                .andExpect(jsonPath("$.contenido[2].origen").value("PRODUCCION_PEDIDO"));
        // The supplies spent by the automatic production are not given back.
        saldoDe("INSUMO", e.queso()).andExpect(jsonPath("$[0].cantidad").value(700.0));
        movimientosDe("INSUMO", e.queso()).andExpect(jsonPath("$.total").value(2));
    }

    @Test
    void devolver_un_pedido_que_no_desconto_no_mueve_nada() throws Exception {
        Escenario e = carne("10", "1000", "20");
        String antes = todo();

        stock.devolverPedido(PEDIDO, 37, usuarioId);

        assertThat(todo()).isEqualTo(antes);
    }

    // ---------- idempotency ----------

    @Test
    void descontar_dos_veces_el_mismo_pedido_mueve_una_sola_vez() throws Exception {
        Escenario e = carne("2", "1000", "20");
        stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 5), usuarioId);
        String despuesDeLaPrimera = todo();

        ResultadoPedidoStock otra = stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 5), usuarioId);

        assertThat(otra.yaDescontado()).isTrue();
        assertThat(otra.avisos()).isEmpty();
        assertThat(otra.productos()).hasSize(1);
        assertThat(otra.productos().getFirst().producto()).isEqualTo("Carne");
        assertThat(otra.productos().getFirst().egresadas()).isEqualByComparingTo("5");
        assertThat(otra.productos().getFirst().producidas()).isEqualByComparingTo("3");
        assertThat(todo()).isEqualTo(despuesDeLaPrimera);
    }

    @Test
    void devolver_dos_veces_reingresa_una_sola_vez_y_no_se_vuelve_a_descontar() throws Exception {
        Escenario e = carne("10", "1000", "20");
        stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 3), usuarioId);
        stock.devolverPedido(PEDIDO, 37, usuarioId);
        String despuesDeDevolver = todo();

        stock.devolverPedido(PEDIDO, 37, usuarioId);
        ResultadoPedidoStock otra = stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 3), usuarioId);

        assertThat(otra.yaDescontado()).isTrue();
        assertThat(todo()).isEqualTo(despuesDeDevolver);
        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(10.0));
    }

    @Test
    void otro_pedido_con_el_mismo_producto_descuenta_aparte() throws Exception {
        Escenario e = carne("10", "1000", "20");

        stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 3), usuarioId);
        stock.descontarPedido(PEDIDO + 1, 38, lineas(e.carne(), 2), usuarioId);

        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(5.0));
        movimientosDe("PRODUCTO", e.carne())
                .andExpect(jsonPath("$.contenido[*].motivo", contains(equalTo("Pedido N° 38"), equalTo("Pedido N° 37"), nullValue())));
    }

    // ---------- the movements screen ----------

    @Test
    void la_pantalla_de_movimientos_filtra_y_ordena_los_origenes_de_pedidos() throws Exception {
        Escenario e = carne("2", "1000", "20");
        stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 5), usuarioId);
        stock.devolverPedido(PEDIDO, 37, usuarioId);

        for (String origen : List.of("PEDIDO", "PRODUCCION_PEDIDO", "CANCELACION_PEDIDO")) {
            mvc.perform(get("/api/stock/movimientos").param("tipo", "PRODUCTO").param("origen", origen).with(duenio))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(1))
                    .andExpect(jsonPath("$.contenido[0].origen").value(origen));
        }
        // As the table words them: Ajuste, Cancelación de pedido, Pedido, Producción por pedido.
        mvc.perform(get("/api/stock/movimientos").param("tipo", "PRODUCTO").param("orden", "origen,asc").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].origen",
                        contains("AJUSTE", "CANCELACION_PEDIDO", "PEDIDO", "PRODUCCION_PEDIDO")));
    }

    // ---------- concurrency: lock order and idempotency under a race ----------

    @Test
    void el_mismo_pedido_a_la_vez_mueve_una_sola_vez() throws Exception {
        Escenario e = carne("2", "1000", "20");
        List<ResultadoPedidoStock> resultados = enParalelo(8, i -> stock.descontarPedido(PEDIDO, 37, lineas(e.carne(), 5), usuarioId));

        assertThat(resultados).filteredOn(r -> !r.yaDescontado()).hasSize(1);
        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad").value(0.0));
        saldoDe("INSUMO", e.queso()).andExpect(jsonPath("$[0].cantidad").value(700.0));
        movimientosDe("PRODUCTO", e.carne()).andExpect(jsonPath("$.total").value(3));
    }

    @Test
    void pedidos_cruzados_con_produccion_a_la_vez_no_se_bloquean_entre_si() throws Exception {
        Escenario e = carne("0", "100000", "1000");
        long jyq = crearProducto("Jamón y queso");
        definirReceta(jyq, 1, ing(e.queso(), "50"));

        // Products listed in opposite orders, all producing and spending the same supplies, while
        // manual productions run too: a lock taken out of the global order would deadlock (Postgres
        // aborts one with an error) or time out.
        List<ResultadoPedidoStock> resultados = enParalelo(16, i -> {
            if (i % 4 == 3) {
                json(post("/api/stock/productos/{id}/ingresos", e.carne()), "{\"cantidad\":1,\"usarInsumos\":true}")
                        .andExpect(status().isCreated());
                return null;
            }
            List<CantidadProductoPedido> l = i % 2 == 0 ? lineas(e.carne(), 1, jyq, 1) : lineas(jyq, 1, e.carne(), 1);
            return stock.descontarPedido(PEDIDO + i, i + 1, l, usuarioId);
        });

        assertThat(resultados).filteredOn(r -> r != null && r.yaDescontado()).isEmpty();
        // An order that runs after a manual production takes that empanada instead of producing one,
        // so how many of the 4 manual ones stay depends on timing; nothing is lost or counted twice:
        // stock = 4 manual + what the 12 orders produced - the 12 they took.
        List<StockProductoPedido> deCarne = resultados.stream().filter(r -> r != null)
                .flatMap(r -> r.productos().stream()).filter(p -> p.productoId().equals(e.carne())).toList();
        assertThat(deCarne).hasSize(12).allSatisfy(p -> assertThat(p.egresadas()).isEqualByComparingTo("1"));
        BigDecimal producidas = deCarne.stream().map(StockProductoPedido::producidas)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        saldoDe("PRODUCTO", e.carne()).andExpect(jsonPath("$[0].cantidad")
                .value(BigDecimal.valueOf(4).add(producidas).subtract(BigDecimal.valueOf(12)).doubleValue()));
        saldoDe("PRODUCTO", jyq).andExpect(jsonPath("$[0].cantidad").value(0.0));
    }

    private interface Tarea {
        ResultadoPedidoStock correr(int i) throws Exception;
    }

    private static List<ResultadoPedidoStock> enParalelo(int n, Tarea tarea) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<ResultadoPedidoStock>> futuros = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int indice = i;
                Callable<ResultadoPedidoStock> c = () -> {
                    largada.await();
                    return tarea.correr(indice);
                };
                futuros.add(pool.submit(c));
            }
            largada.countDown();
            List<ResultadoPedidoStock> resultados = new ArrayList<>();
            for (Future<ResultadoPedidoStock> f : futuros) {
                resultados.add(f.get(60, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            pool.shutdownNow();
        }
    }
}
