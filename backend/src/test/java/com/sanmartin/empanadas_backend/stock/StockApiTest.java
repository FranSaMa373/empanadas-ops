package com.sanmartin.empanadas_backend.stock;

import com.jayway.jsonpath.JsonPath;
import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Stock of supplies and empanadas through the REST interface only: every effect is read back
 * from /api/stock/saldos and /api/stock/movimientos, never from the tables. The one exception is
 * {@link #verificarLibro()}, which checks an internal invariant no endpoint exposes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StockApiTest {

    private static final String DUENIO_EMAIL = "duenio@stock.test";
    private static final String DUENIO_NOMBRE = "Dueño";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;

    private final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    private final RequestPostProcessor empleado = user("empleado@stock.test").roles("EMPLEADO");

    @BeforeEach
    void setUp() {
        limpiar();
        Usuario u = new Usuario();
        u.setNombre(DUENIO_NOMBRE);
        u.setEmail(DUENIO_EMAIL);
        u.setPasswordHash("unused");
        u.setRol(Rol.DUENIO);
        usuarios.save(u);
    }

    /** Every scenario ends by checking the ledger, then cleans up even if that check fails. */
    @AfterEach
    void alTerminar() {
        try {
            verificarLibro();
        } finally {
            limpiar();
        }
    }

    /**
     * The invariant of the ledger (S2, S18 item 13): the movements of each item add up to its
     * balance, whatever the scenario did, including rejected requests. Read with JDBC on purpose,
     * the only place this test looks at the tables: no endpoint exposes the sum, and an API that
     * computed it would be checking itself.
     */
    private void verificarLibro() {
        List<String> descuadres = jdbc.queryForList("""
                SELECT s.tipo_item || ' ' || s.item_id || ': saldo ' || s.cantidad
                       || ', movimientos ' || coalesce(sum(m.cantidad), 0)
                FROM saldo_stock s
                LEFT JOIN movimiento_stock m ON m.tipo_item = s.tipo_item AND m.item_id = s.item_id
                GROUP BY s.tipo_item, s.item_id, s.cantidad
                HAVING s.cantidad <> coalesce(sum(m.cantidad), 0)
                """, String.class);
        assertThat(descuadres).as("items whose movements do not add up to their balance").isEmpty();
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

    // ---------- helpers ----------

    /**
     * A fresh Idempotency-Key per request (S18 item 16): every call of these tests is a new
     * submission; repeated keys are covered by IdempotenciaApiTest.
     */
    private static RequestPostProcessor nuevaClave() {
        return request -> {
            request.addHeader("Idempotency-Key", UUID.randomUUID().toString());
            return request;
        };
    }

    /** Real double-submit CSRF (see AbastecimientoApiTest for why not SecurityMockMvc's csrf()). */
    private RequestPostProcessor csrf() {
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

    private static long leerLong(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    private ResultActions json(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(duenio).with(csrf()).with(nuevaClave()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long crearInsumo(String nombre, String unidadBase) throws Exception {
        return leerLong(json(post("/api/insumos"), "{\"nombre\":\"%s\",\"unidadBase\":\"%s\"}".formatted(nombre, unidadBase))
                .andExpect(status().isCreated()), "$.id");
    }

    private static String compra(long insumoId, String cantidad, String unidad) {
        return """
                {"fecha":"%s","proveedor":"Mayorista","items":[
                  {"insumoId":%d,"cantidad":%s,"unidad":"%s","costoCentavos":1000000}]}
                """.formatted(HOY, insumoId, cantidad, unidad);
    }

    private ResultActions comprar(String body) throws Exception {
        return json(post("/api/compras"), body).andExpect(status().isCreated());
    }

    private ResultActions corregir(long compraId, String body) throws Exception {
        return json(post("/api/compras/{id}/corregir", compraId), body);
    }

    private void anular(long compraId) throws Exception {
        mvc.perform(post("/api/compras/{id}/anular", compraId).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());
    }

    private ResultActions egresar(String tipo, long itemId, String cantidad, String motivo) throws Exception {
        String body = motivo == null ? "{\"cantidad\":%s}".formatted(cantidad)
                : "{\"cantidad\":%s,\"motivo\":\"%s\"}".formatted(cantidad, motivo);
        return json(post("/api/stock/{tipo}/{id}/egresos", tipo, itemId), body);
    }

    private ResultActions ajustar(String tipo, long itemId, String contado, String visto) throws Exception {
        return json(put("/api/stock/{tipo}/{id}", tipo, itemId),
                "{\"contado\":%s,\"visto\":%s}".formatted(contado, visto));
    }

    private ResultActions ingresarEmpanadas(long productoId, String cantidad, boolean usarInsumos) throws Exception {
        return json(post("/api/stock/productos/{id}/ingresos", productoId),
                "{\"cantidad\":%s,\"usarInsumos\":%s}".formatted(cantidad, usarInsumos));
    }

    private ResultActions ingresarEmpanadas(long productoId, String cantidad, boolean usarInsumos, String motivo)
            throws Exception {
        return json(post("/api/stock/productos/{id}/ingresos", productoId),
                "{\"cantidad\":%s,\"usarInsumos\":%s,\"motivo\":\"%s\"}".formatted(cantidad, usarInsumos, motivo));
    }

    private ResultActions ingresarInsumo(long insumoId, String cantidad, String motivo) throws Exception {
        String body = motivo == null ? "{\"cantidad\":%s}".formatted(cantidad)
                : "{\"cantidad\":%s,\"motivo\":\"%s\"}".formatted(cantidad, motivo);
        return json(post("/api/stock/insumos/{id}/ingresos", insumoId), body);
    }

    /** The batch command of a tab: {@code tipo} is "insumos" or "productos", {@code lineas} JSON objects. */
    private ResultActions lote(String tipo, String... lineas) throws Exception {
        return json(post("/api/stock/{tipo}/movimientos", tipo), "{\"lineas\":[%s]}".formatted(String.join(",", lineas)));
    }

    private ResultActions movimientosOrdenados(String orden) throws Exception {
        return mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("orden", orden).with(duenio));
    }

    /** Initial count of a supply that has no stock yet (the first AJUSTE, as the user will do it). */
    private void cargarStockInicial(long insumoId, String contado) throws Exception {
        ajustar("insumos", insumoId, contado, "0").andExpect(status().isOk());
    }

    private long crearProducto(String nombre) throws Exception {
        return leerLong(json(post("/api/productos"), "{\"nombre\":\"%s\"}".formatted(nombre))
                .andExpect(status().isCreated()), "$.id");
    }

    /** {@code ingredientes}: pairs as built by {@link #ing}. */
    private void definirReceta(long productoId, int rinde, String... ingredientes) throws Exception {
        long version = leerLong(mvc.perform(get("/api/productos/{id}", productoId).with(duenio)), "$.version");
        json(put("/api/productos/{id}/receta", productoId), "{\"rinde\":%d,\"version\":%d,\"ingredientes\":[%s]}"
                .formatted(rinde, version, String.join(",", ingredientes)))
                .andExpect(status().isOk());
    }

    private static String ing(long insumoId, String cantidad) {
        return "{\"insumoId\":%d,\"cantidad\":%s}".formatted(insumoId, cantidad);
    }

    private ResultActions saldos(String tipo) throws Exception {
        return mvc.perform(get("/api/stock/saldos").param("tipo", tipo).with(duenio)).andExpect(status().isOk());
    }

    /** The balance of one item as the API reports it: absent = 0. */
    private ResultActions saldoDe(String tipo, long itemId) throws Exception {
        return mvc.perform(get("/api/stock/saldos").param("tipo", tipo).param("ids", String.valueOf(itemId)).with(duenio))
                .andExpect(status().isOk());
    }

    private ResultActions movimientos(String tipo) throws Exception {
        return mvc.perform(get("/api/stock/movimientos").param("tipo", tipo).with(duenio)).andExpect(status().isOk());
    }

    private ResultActions movimientosDe(String tipo, long itemId) throws Exception {
        return mvc.perform(get("/api/stock/movimientos").param("tipo", tipo).param("itemId", String.valueOf(itemId))
                .with(duenio)).andExpect(status().isOk());
    }

    private String cuerpo(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    /** Every balance and every movement of both item types: a rejected request must not change it. */
    private String estado() throws Exception {
        return cuerpo(saldos("INSUMO")) + cuerpo(saldos("PRODUCTO"))
                + cuerpo(mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("tamanio", "100").with(duenio)))
                + cuerpo(mvc.perform(get("/api/stock/movimientos").param("tipo", "PRODUCTO").param("tamanio", "100").with(duenio)));
    }

    private static ResultActions problema(ResultActions result, String detail) throws Exception {
        return result.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(detail));
    }

    // ---------- S3: purchases move stock ----------

    @Test
    void una_compra_registrada_ingresa_cada_linea_con_su_codigo_y_usuario() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        ResultActions alta = comprar("""
                {"fecha":"%s","items":[
                  {"insumoId":%d,"cantidad":5,"unidad":"KILOGRAMO","costoCentavos":1000000},
                  {"insumoId":%d,"cantidad":15,"unidad":"UNIDAD","costoCentavos":1500000}]}
                """.formatted(HOY, queso, tapas));
        long compraId = leerLong(alta, "$.id");
        long codigo = leerLong(alta, "$.codigo");

        saldoDe("INSUMO", queso).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].itemId").value(queso))
                .andExpect(jsonPath("$[0].cantidad").value(5000.0));
        saldoDe("INSUMO", tapas).andExpect(jsonPath("$[0].cantidad").value(15.0));

        movimientosDe("INSUMO", queso)
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].tipoItem").value("INSUMO"))
                .andExpect(jsonPath("$.contenido[0].itemId").value(queso))
                .andExpect(jsonPath("$.contenido[0].item").value("Queso"))
                .andExpect(jsonPath("$.contenido[0].unidadBase").value("GRAMO"))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("COMPRA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(5000.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].saldo").value(5000.0))
                .andExpect(jsonPath("$.contenido[0].compraId").value(compraId))
                .andExpect(jsonPath("$.contenido[0].compraCodigo").value("CO-" + codigo))
                .andExpect(jsonPath("$.contenido[0].loteId").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE))
                .andExpect(jsonPath("$.contenido[0].fecha").isNotEmpty());
        movimientosDe("INSUMO", tapas)
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("COMPRA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(15.0))
                .andExpect(jsonPath("$.contenido[0].unidadBase").value("UNIDAD"))
                .andExpect(jsonPath("$.contenido[0].compraCodigo").value("CO-" + codigo));
    }

    @Test
    void anular_una_compra_egresa_lo_que_habia_ingresado() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        ResultActions alta = comprar(compra(queso, "5", "KILOGRAMO"));
        long compraId = leerLong(alta, "$.id");
        long codigo = leerLong(alta, "$.codigo");

        anular(compraId);

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("ANULACION_COMPRA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-5000.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].saldo").value(0.0))
                .andExpect(jsonPath("$.contenido[0].compraId").value(compraId))
                .andExpect(jsonPath("$.contenido[0].compraCodigo").value("CO-" + codigo))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE))
                .andExpect(jsonPath("$.contenido[1].origen").value("COMPRA"));
    }

    /** The user's example: "si corrige una compra y pone que en vez de 5 compro 7, se suman exactamente dos". */
    @Test
    void corregir_de_5_a_7_kilos_suma_exactamente_dos_aunque_ya_se_haya_gastado() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        ResultActions alta = comprar(compra(queso, "5", "KILOGRAMO"));
        long codigo = leerLong(alta, "$.codigo");
        egresar("insumos", queso, "4000", "Pizzas").andExpect(status().isCreated());

        long reemplazo = leerLong(corregir(leerLong(alta, "$.id"), compra(queso, "7", "KILOGRAMO"))
                .andExpect(status().isCreated()), "$.id");

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(3000.0));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("CORRECCION_COMPRA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(2000.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].saldo").value(3000.0))
                .andExpect(jsonPath("$.contenido[0].compraId").value(reemplazo))
                .andExpect(jsonPath("$.contenido[0].compraCodigo").value("CO-" + codigo))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE));
    }

    @Test
    void anular_una_compra_ya_consumida_se_frena_en_cero_y_registra_lo_pedido() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long compraId = leerLong(comprar(compra(queso, "5", "KILOGRAMO")), "$.id");
        egresar("insumos", queso, "4000", null).andExpect(status().isCreated());

        anular(compraId);

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("ANULACION_COMPRA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-1000.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(-5000.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(0.0));
    }

    @Test
    void corregir_hacia_abajo_por_debajo_de_cero_se_frena_en_cero() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long compraId = leerLong(comprar(compra(queso, "5", "KILOGRAMO")), "$.id");
        egresar("insumos", queso, "4000", null).andExpect(status().isCreated());

        corregir(compraId, compra(queso, "2", "KILOGRAMO")).andExpect(status().isCreated());

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("CORRECCION_COMPRA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-1000.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(-3000.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(0.0));
    }

    @Test
    void corregir_quitando_un_insumo_egresa_ese_insumo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long compraId = leerLong(comprar("""
                {"fecha":"%s","items":[
                  {"insumoId":%d,"cantidad":1,"unidad":"KILOGRAMO","costoCentavos":1000000},
                  {"insumoId":%d,"cantidad":15,"unidad":"UNIDAD","costoCentavos":1500000}]}
                """.formatted(HOY, queso, tapas)), "$.id");

        corregir(compraId, compra(queso, "1", "KILOGRAMO")).andExpect(status().isCreated());

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(1000.0));
        saldoDe("INSUMO", tapas).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientosDe("INSUMO", queso).andExpect(jsonPath("$.total").value(1));
        movimientosDe("INSUMO", tapas)
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("CORRECCION_COMPRA"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-15.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()));
    }

    @Test
    void corregir_sin_cambios_o_solo_el_costo_no_genera_movimientos() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long compraId = leerLong(comprar(compra(queso, "5", "KILOGRAMO")), "$.id");

        // Nothing changed: the same purchase comes back.
        corregir(compraId, compra(queso, "5", "KILOGRAMO")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(compraId));
        // Only the cost changed: a new version, but the same quantity (delta 0).
        corregir(compraId, compra(queso, "5", "KILOGRAMO").replace("1000000", "2000000"))
                .andExpect(status().isCreated());

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(5000.0));
        movimientos("INSUMO").andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].origen").value("COMPRA"));
    }

    @Test
    void una_correccion_invalida_deja_el_stock_igual() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long compraId = leerLong(comprar(compra(queso, "5", "KILOGRAMO")), "$.id");
        String antes = estado();

        corregir(compraId, compra(queso, "7", "LITRO")).andExpect(status().isBadRequest());
        corregir(compraId, compra(queso, "0", "KILOGRAMO")).andExpect(status().isBadRequest());

        assertThat(estado()).isEqualTo(antes);
    }

    // ---------- S4: manual supply egress ----------

    @Test
    void egreso_manual_resta_y_deja_el_motivo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(queso, "1", "KILOGRAMO"));

        egresar("insumos", queso, "300", "Se echó a perder")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemId").value(queso))
                .andExpect(jsonPath("$.cantidad").value(700.0));

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(700.0));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("EGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-300.0))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].saldo").value(700.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Se echó a perder"))
                .andExpect(jsonPath("$.contenido[0].compraId").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].compraCodigo").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE));
    }

    @Test
    void egresar_mas_de_lo_que_hay_avisa_y_no_guarda_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(queso, "1", "KILOGRAMO"));
        String antes = estado();

        problema(egresar("insumos", queso, "1500", "Pizzas").andExpect(status().isConflict()),
                "No hay stock suficiente de 'Queso': hay 1000 g y se quieren egresar 1500 g");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void egresar_cero_o_negativo_da_400_y_no_guarda_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(queso, "1", "KILOGRAMO"));
        String antes = estado();

        egresar("insumos", queso, "0", null).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        egresar("insumos", queso, "-5", null).andExpect(status().isBadRequest());
        egresar("insumos", queso, "10", "x".repeat(201)).andExpect(status().isBadRequest());

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void egresar_un_insumo_inexistente_da_404() throws Exception {
        String antes = estado();

        problema(egresar("insumos", 999_999, "10", null).andExpect(status().isNotFound()),
                "No existe el insumo 999999");
        problema(ajustar("insumos", 999_999, "10", "0").andExpect(status().isNotFound()),
                "No existe el insumo 999999");

        assertThat(estado()).isEqualTo(antes);
    }

    // ---------- S5: adjustment ----------

    @Test
    void el_primer_ajuste_desde_cero_carga_el_stock_inicial() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");

        ajustar("insumos", queso, "2500", "0")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemId").value(queso))
                .andExpect(jsonPath("$.cantidad").value(2500.0));

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(2500.0));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(2500.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(2500.0))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE));
    }

    @Test
    void con_movimientos_de_stock_no_se_puede_cambiar_la_unidad_del_insumo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "5000"); // stock without any purchase
        String antes = estado();

        json(put("/api/insumos/{id}", queso), "{\"nombre\":\"Queso cremoso\",\"unidadBase\":\"UNIDAD\",\"version\":0}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("No se puede cambiar la unidad de un insumo que ya tiene "
                        + "movimientos de stock. Creá un insumo nuevo y desactivá este."));

        // Rejected as a whole: neither the unit nor the name changed, and the ledger is untouched.
        mvc.perform(get("/api/insumos").with(duenio))
                .andExpect(jsonPath("$[?(@.id == %d)].unidadBase".formatted(queso)).value("GRAMO"))
                .andExpect(jsonPath("$[?(@.id == %d)].nombre".formatted(queso)).value("Queso"));
        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void con_solo_un_ajuste_de_stock_la_unidad_deja_de_ser_editable() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStockInicial(queso, "5000"); // no purchase at all: only the movement blocks the unit

        mvc.perform(get("/api/insumos").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].unidadEditable".formatted(queso)).value(contains(false)))
                .andExpect(jsonPath("$[?(@.id == %d)].unidadEditable".formatted(tapas)).value(contains(true)));
        json(put("/api/insumos/{id}", queso), "{\"nombre\":\"Queso cremoso\",\"version\":0}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadEditable").value(false));
    }

    @Test
    void ajustar_hacia_abajo_registra_la_diferencia_negativa() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "2500");

        ajustar("insumos", queso, "2000", "2500").andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(2000.0));

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(2000.0));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-500.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(2000.0));
    }

    @Test
    void ajustar_con_un_saldo_visto_viejo_da_409_y_no_guarda_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(queso, "1", "KILOGRAMO"));
        String antes = estado();

        problema(ajustar("insumos", queso, "500", "0").andExpect(status().isConflict()),
                "El stock de 'Queso' cambió mientras lo editabas: ahora hay 1000 g. Revisá el número y volvé a intentar.");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void ajustar_al_mismo_valor_no_genera_movimiento() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(queso, "1", "KILOGRAMO"));
        String antes = estado();

        ajustar("insumos", queso, "1000", "1000").andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(1000.0));

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void ajustar_a_un_valor_negativo_da_400_y_no_guarda_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(queso, "1", "KILOGRAMO"));
        String antes = estado();

        ajustar("insumos", queso, "-1", "1000").andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(estado()).isEqualTo(antes);
    }

    // ---------- S6: empanada ingress with "usar insumos actuales" ----------

    @Test
    void ingresar_empanadas_con_el_tilde_gasta_los_insumos_de_la_receta() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStockInicial(queso, "1000");
        cargarStockInicial(tapas, "20");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"), ing(tapas, "1"));

        ingresarEmpanadas(carne, "3", true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemId").value(carne))
                .andExpect(jsonPath("$.cantidad").value(3.0));

        saldoDe("PRODUCTO", carne).andExpect(jsonPath("$[0].cantidad").value(3.0));
        ResultActions producidas = movimientos("PRODUCTO")
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].tipoItem").value("PRODUCTO"))
                .andExpect(jsonPath("$.contenido[0].itemId").value(carne))
                .andExpect(jsonPath("$.contenido[0].item").value("Carne"))
                .andExpect(jsonPath("$.contenido[0].unidadBase").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("PRODUCCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(3.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(3.0))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE));
        long lote = leerLong(producidas, "$.contenido[0].id");

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(700.0));
        saldoDe("INSUMO", tapas).andExpect(jsonPath("$[0].cantidad").value(17.0));
        movimientosDe("INSUMO", queso)
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("CONSUMO_PRODUCCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-300.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(700.0))
                .andExpect(jsonPath("$.contenido[0].loteId").value(lote))
                .andExpect(jsonPath("$.contenido[0].motivo").value("3 × Carne"));
        movimientosDe("INSUMO", tapas)
                .andExpect(jsonPath("$.contenido[0].origen").value("CONSUMO_PRODUCCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-3.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(17.0))
                .andExpect(jsonPath("$.contenido[0].loteId").value(lote))
                .andExpect(jsonPath("$.contenido[0].motivo").value("3 × Carne"));
    }

    @Test
    void con_una_receta_de_rinde_12_cada_insumo_se_gasta_en_proporcion() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStockInicial(queso, "1000");
        cargarStockInicial(tapas, "24");
        long carne = crearProducto("Carne");
        definirReceta(carne, 12, ing(queso, "1000"), ing(tapas, "12"));

        ingresarEmpanadas(carne, "5", true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(5.0));

        // 1000 g × 5 / 12 = 416.6667 (4 decimals, half up); 12 u × 5 / 12 = 5 u.
        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(583.3333));
        saldoDe("INSUMO", tapas).andExpect(jsonPath("$[0].cantidad").value(19.0));
        movimientosDe("INSUMO", queso)
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-416.6667))
                .andExpect(jsonPath("$.contenido[0].motivo").value("5 × Carne"));
        movimientosDe("INSUMO", tapas).andExpect(jsonPath("$.contenido[0].cantidad").value(-5.0));
    }

    @Test
    void con_el_tilde_y_un_insumo_que_no_alcanza_avisa_y_no_guarda_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long cebolla = crearInsumo("Cebolla", "GRAMO");
        cargarStockInicial(queso, "100");
        cargarStockInicial(tapas, "2");
        cargarStockInicial(cebolla, "5000");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"), ing(tapas, "1"), ing(cebolla, "50"));
        String antes = estado();

        problema(ingresarEmpanadas(carne, "3", true).andExpect(status().isConflict()),
                "No alcanzan los insumos para 3 × Carne: Queso (se necesitan 300 g, hay 100 g); "
                        + "Tapas (se necesitan 3 u, hay 2 u). "
                        + "Si querés cargarlas igual, destildá \"Usar insumos actuales\".");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void sin_el_tilde_las_empanadas_entran_sin_tocar_los_insumos() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "100");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));
        String insumosAntes = cuerpo(saldos("INSUMO")) + cuerpo(movimientos("INSUMO"));

        ingresarEmpanadas(carne, "5", false).andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemId").value(carne))
                .andExpect(jsonPath("$.cantidad").value(5.0));

        saldoDe("PRODUCTO", carne).andExpect(jsonPath("$[0].cantidad").value(5.0));
        movimientos("PRODUCTO")
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("INGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(5.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(5.0))
                .andExpect(jsonPath("$.contenido[0].loteId").value(nullValue()));
        assertThat(cuerpo(saldos("INSUMO")) + cuerpo(movimientos("INSUMO"))).isEqualTo(insumosAntes);
    }

    // ---------- S7: no recipe, no stock ----------

    @Test
    void un_producto_sin_receta_no_puede_sumar_stock() throws Exception {
        long carne = crearProducto("Carne");
        String antes = estado();

        problema(ingresarEmpanadas(carne, "5", false).andExpect(status().isConflict()),
                "No se puede agregar stock a un producto sin receta");
        problema(ingresarEmpanadas(carne, "5", true).andExpect(status().isConflict()),
                "No se puede agregar stock a un producto sin receta");
        problema(ajustar("productos", carne, "5", "0").andExpect(status().isConflict()),
                "No se puede agregar stock a un producto sin receta");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void un_producto_inexistente_da_404() throws Exception {
        String antes = estado();

        problema(ingresarEmpanadas(999_999, "5", false).andExpect(status().isNotFound()),
                "No existe el producto 999999");
        problema(egresar("productos", 999_999, "1", null).andExpect(status().isNotFound()),
                "No existe el producto 999999");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void las_cantidades_de_empanadas_deben_ser_enteras() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));
        ingresarEmpanadas(carne, "10", false).andExpect(status().isCreated());
        String antes = estado();

        problema(ingresarEmpanadas(carne, "1.5", false).andExpect(status().isBadRequest()),
                "La cantidad de empanadas debe ser un número entero");
        problema(egresar("productos", carne, "0.5", null).andExpect(status().isBadRequest()),
                "La cantidad de empanadas debe ser un número entero");
        problema(ajustar("productos", carne, "2.5", "10").andExpect(status().isBadRequest()),
                "La cantidad de empanadas debe ser un número entero");

        assertThat(estado()).isEqualTo(antes);
    }

    // ---------- S8: empanada egress and adjustment ----------

    @Test
    void las_empanadas_se_egresan_y_ajustan_como_los_insumos() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));
        ingresarEmpanadas(carne, "10", false).andExpect(status().isCreated());

        egresar("productos", carne, "4", "Se quemaron").andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemId").value(carne))
                .andExpect(jsonPath("$.cantidad").value(6.0));
        movimientos("PRODUCTO")
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("EGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-4.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(6.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Se quemaron"));

        String antes = estado();
        problema(egresar("productos", carne, "7", null).andExpect(status().isConflict()),
                "No hay stock suficiente de 'Carne': hay 6 u y se quieren egresar 7 u");
        problema(ajustar("productos", carne, "8", "10").andExpect(status().isConflict()),
                "El stock de 'Carne' cambió mientras lo editabas: ahora hay 6 u. Revisá el número y volvé a intentar.");
        assertThat(estado()).isEqualTo(antes);

        ajustar("productos", carne, "8", "6").andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(8.0));
        ajustar("productos", carne, "0", "8").andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(0.0));

        saldoDe("PRODUCTO", carne).andExpect(jsonPath("$[0].cantidad").value(0.0));
        movimientos("PRODUCTO")
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-8.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(0.0))
                .andExpect(jsonPath("$.contenido[1].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[1].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[1].cantidad").value(2.0))
                .andExpect(jsonPath("$.contenido[1].saldo").value(8.0));
    }

    // ---------- queries ----------

    @Test
    void los_saldos_se_filtran_por_tipo_y_por_ids() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStockInicial(queso, "1000");
        cargarStockInicial(tapas, "20");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));
        ingresarEmpanadas(carne, "4", false).andExpect(status().isCreated());

        saldos("INSUMO").andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].itemId").value(queso))
                .andExpect(jsonPath("$[0].cantidad").value(1000.0))
                .andExpect(jsonPath("$[1].itemId").value(tapas))
                .andExpect(jsonPath("$[1].cantidad").value(20.0));
        // S18 item 19: one element per requested id, 0 for an item without balance row.
        mvc.perform(get("/api/stock/saldos").param("tipo", "INSUMO").param("ids", tapas + "," + 999_999).with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].itemId").value(tapas))
                .andExpect(jsonPath("$[0].cantidad").value(20.0))
                .andExpect(jsonPath("$[1].itemId").value(999_999))
                .andExpect(jsonPath("$[1].cantidad").value(0));
        saldos("PRODUCTO").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].itemId").value(carne))
                .andExpect(jsonPath("$[0].cantidad").value(4.0));

        mvc.perform(get("/api/stock/saldos").param("tipo", "OTRO").with(duenio)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/stock/saldos").with(duenio)).andExpect(status().isBadRequest());
    }

    /** S18 item 19: the caller asks for some ids and gets exactly those, never a gap to fill. */
    @Test
    void los_saldos_por_ids_devuelven_uno_por_id_pedido_con_cero_si_nunca_se_movio() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long aceite = crearInsumo("Aceite", "MILILITRO");
        cargarStockInicial(tapas, "20");
        String antes = estado();

        mvc.perform(get("/api/stock/saldos").param("tipo", "INSUMO")
                        .param("ids", aceite + "," + tapas + "," + queso).with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].itemId").value(queso))
                .andExpect(jsonPath("$[0].cantidad").value(0))
                .andExpect(jsonPath("$[1].itemId").value(tapas))
                .andExpect(jsonPath("$[1].cantidad").value(20.0))
                .andExpect(jsonPath("$[2].itemId").value(aceite))
                .andExpect(jsonPath("$[2].cantidad").value(0));
        // A product id that only exists as a supply has no product stock: 0 as well.
        mvc.perform(get("/api/stock/saldos").param("tipo", "PRODUCTO").param("ids", String.valueOf(tapas)).with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].itemId").value(tapas))
                .andExpect(jsonPath("$[0].cantidad").value(0));
        // Without ids, unchanged: only the items with a balance row. Reading creates no row.
        saldos("INSUMO").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].itemId").value(tapas));
        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void los_movimientos_se_filtran_y_paginan_del_mas_nuevo_al_mas_viejo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        comprar(compra(queso, "1", "KILOGRAMO"));                       // 1: INGRESO queso
        egresar("insumos", queso, "100", null).andExpect(status().isCreated()); // 2: EGRESO queso
        cargarStockInicial(tapas, "20");                                 // 3: INGRESO AJUSTE tapas
        ajustar("insumos", queso, "800", "900").andExpect(status().isOk()); // 4: EGRESO AJUSTE queso

        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.contenido[0].itemId").value(queso))
                .andExpect(jsonPath("$.contenido[0].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[1].itemId").value(tapas))
                .andExpect(jsonPath("$.contenido[2].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[3].tipo").value("INGRESO"));
        movimientos("PRODUCTO").andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.contenido", hasSize(0)));
        movimientosDe("INSUMO", queso).andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[0].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[1].origen").value("EGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[2].origen").value("COMPRA"));
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("origen", "AJUSTE").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].itemId").value(queso))
                .andExpect(jsonPath("$.contenido[1].itemId").value(tapas));
        // An adjustment down is an egress: the type filter finds it.
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("itemId", String.valueOf(queso))
                        .param("movimiento", "EGRESO").with(duenio))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-100.0))
                .andExpect(jsonPath("$.contenido[1].cantidad").value(-100.0));
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("movimiento", "EGRESO")
                        .param("origen", "AJUSTE").with(duenio))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].itemId").value(queso))
                .andExpect(jsonPath("$.contenido[0].saldo").value(800.0));

        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("tamanio", "3").param("pagina", "1").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.tamanio").value(3))
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.totalPaginas").value(2));
    }

    @Test
    void un_tamanio_de_pagina_por_encima_de_100_da_400() throws Exception {
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("tamanio", "101").with(duenio))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("no puede superar 100")));
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("movimiento", "OTRO").with(duenio))
                .andExpect(status().isBadRequest());
        // AJUSTE is an origin now, not a type.
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("movimiento", "AJUSTE").with(duenio))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("origen", "OTRO").with(duenio))
                .andExpect(status().isBadRequest());
    }

    // ---------- S12: sortable movements ----------

    /** Four movements of two supplies, ids ascending in this order. */
    private void cuatroMovimientosParaOrdenar() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        comprar(compra(queso, "1", "KILOGRAMO"));                            // INGRESO COMPRA +1000, saldo 1000
        egresar("insumos", queso, "300", null).andExpect(status().isCreated()); // EGRESO EGRESO_MANUAL -300, saldo 700
        cargarStockInicial(tapas, "20");                                      // INGRESO AJUSTE +20, saldo 20
        ajustar("insumos", queso, "650", "700").andExpect(status().isOk());    // EGRESO AJUSTE -50, saldo 650
    }

    private static org.hamcrest.Matcher<Iterable<? extends Double>> cantidades(Double... valores) {
        return org.hamcrest.Matchers.contains(valores);
    }

    @Test
    void sin_orden_los_movimientos_van_del_mas_nuevo_al_mas_viejo() throws Exception {
        cuatroMovimientosParaOrdenar();
        movimientosOrdenados("").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(-50.0, 20.0, -300.0, 1000.0)));
        movimientosOrdenados("fecha,desc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(-50.0, 20.0, -300.0, 1000.0)));
        movimientosOrdenados("fecha,asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(1000.0, -300.0, 20.0, -50.0)));
    }

    /** The table shows Ingreso/Egreso without sign, so the quantity sorts by its size, not its sign. */
    @Test
    void ordena_por_cantidad_segun_su_tamanio_en_ambos_sentidos() throws Exception {
        cuatroMovimientosParaOrdenar();
        movimientosOrdenados("cantidad,desc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(1000.0, -300.0, -50.0, 20.0)));
        movimientosOrdenados("cantidad,asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(20.0, -50.0, -300.0, 1000.0)));
    }

    @Test
    void ordena_por_saldo_tipo_y_origen_con_el_id_como_desempate() throws Exception {
        cuatroMovimientosParaOrdenar();
        movimientosOrdenados("saldo,desc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(1000.0, -300.0, -50.0, 20.0)));
        movimientosOrdenados("saldo,asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(20.0, -50.0, -300.0, 1000.0)));
        // EGRESO < INGRESO; ties fall back to the id, same direction.
        movimientosOrdenados("tipo,asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(-300.0, -50.0, 1000.0, 20.0)));
        movimientosOrdenados("tipo,desc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(20.0, 1000.0, -50.0, -300.0)));
        // AJUSTE < COMPRA < EGRESO_MANUAL; the two adjustments tie and fall back to the id.
        movimientosOrdenados("origen,asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(20.0, -50.0, 1000.0, -300.0)));
    }

    /** The table shows "Corrección de CO-n" and "Producción": the origin sorts by those words, not by the code. */
    @Test
    void el_origen_se_ordena_por_lo_que_dice_la_tabla() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long compraId = leerLong(comprar(compra(queso, "1", "KILOGRAMO")), "$.id");   // COMPRA +1000
        corregir(compraId, compra(queso, "2", "KILOGRAMO")).andExpect(status().isCreated()); // CORRECCION_COMPRA +1000
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));
        ingresarEmpanadas(carne, "3", true).andExpect(status().isCreated());           // CONSUMO_PRODUCCION -300
        egresar("insumos", queso, "7", null).andExpect(status().isCreated());          // EGRESO_MANUAL -7

        // Compra < Corrección de < Manual < Producción.
        movimientosOrdenados("origen,asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].origen",
                        org.hamcrest.Matchers.contains("COMPRA", "CORRECCION_COMPRA", "EGRESO_MANUAL", "CONSUMO_PRODUCCION")));
        movimientosOrdenados("origen,desc").andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].origen",
                        org.hamcrest.Matchers.contains("CONSUMO_PRODUCCION", "EGRESO_MANUAL", "CORRECCION_COMPRA", "COMPRA")));
    }

    @Test
    void el_orden_se_combina_con_los_filtros_y_la_paginacion() throws Exception {
        cuatroMovimientosParaOrdenar();
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("origen", "AJUSTE")
                        .param("orden", "saldo,asc").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(20.0, -50.0)));
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").param("orden", "cantidad,desc")
                        .param("tamanio", "3").param("pagina", "1").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].cantidad", cantidades(20.0)))
                .andExpect(jsonPath("$.total").value(4));
    }

    /** Item and user names come from other modules: the database cannot sort by them. */
    @Test
    void un_orden_desconocido_da_400() throws Exception {
        String detalle = "El orden \"%s\" no es válido: usá <campo>,asc o <campo>,desc con campo fecha, tipo, origen, cantidad, saldo";
        for (String orden : new String[] {"item,asc", "usuario,desc", "fecha", "fecha,arriba", "cantidad,asc,desc"}) {
            problema(movimientosOrdenados(orden).andExpect(status().isBadRequest()), detalle.formatted(orden));
        }
    }

    // ---------- S15: manual supply ingress, motivo on empanada ingress ----------

    @Test
    void ingreso_manual_de_un_insumo_suma_y_deja_el_motivo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "100");

        ingresarInsumo(queso, "250.1234", "Me lo prestó el vecino")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemId").value(queso))
                .andExpect(jsonPath("$.cantidad").value(350.1234));

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(350.1234));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].itemId").value(queso))
                .andExpect(jsonPath("$.contenido[0].item").value("Queso"))
                .andExpect(jsonPath("$.contenido[0].unidadBase").value("GRAMO"))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("INGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(250.1234))
                .andExpect(jsonPath("$.contenido[0].solicitada").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].saldo").value(350.1234))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Me lo prestó el vecino"))
                .andExpect(jsonPath("$.contenido[0].compraId").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].loteId").value(nullValue()))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE));

        ingresarInsumo(queso, "10", null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(360.1234));
        movimientos("INSUMO").andExpect(jsonPath("$.contenido[0].motivo").value(nullValue()));
    }

    @Test
    void un_ingreso_de_insumo_invalido_da_400_o_404_y_no_guarda_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "100");
        String antes = estado();

        ingresarInsumo(queso, "0", null).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        ingresarInsumo(queso, "-5", null).andExpect(status().isBadRequest());
        ingresarInsumo(queso, "1.12345", null).andExpect(status().isBadRequest());
        ingresarInsumo(queso, "10", "x".repeat(201)).andExpect(status().isBadRequest());
        problema(ingresarInsumo(999_999, "10", null).andExpect(status().isNotFound()), "No existe el insumo 999999");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void el_motivo_del_ingreso_de_empanadas_queda_en_el_movimiento_del_producto() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "1000");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));

        ingresarEmpanadas(carne, "2", false, "Sobraron del evento").andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(2.0));
        movimientos("PRODUCTO")
                .andExpect(jsonPath("$.contenido[0].origen").value("INGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(2.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Sobraron del evento"));

        ingresarEmpanadas(carne, "3", true, "Tanda de la mañana").andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(5.0));
        movimientos("PRODUCTO")
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[0].origen").value("PRODUCCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(3.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(5.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Tanda de la mañana"));
        // The supplies spent keep saying which batch took them.
        movimientosDe("INSUMO", queso)
                .andExpect(jsonPath("$.contenido[0].origen").value("CONSUMO_PRODUCCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-300.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("3 × Carne"));
    }

    @Test
    void un_motivo_de_mas_de_200_caracteres_en_el_ingreso_de_empanadas_da_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));
        String antes = estado();

        ingresarEmpanadas(carne, "2", false, "x".repeat(201)).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(estado()).isEqualTo(antes);
    }

    // ---------- S16: several items in one transaction ----------

    private static String lineaInsumo(long insumoId, String operacion, String cantidad, String visto, String motivo) {
        return "{\"insumoId\":%d,\"operacion\":\"%s\",\"cantidad\":%s%s%s}".formatted(insumoId, operacion, cantidad,
                visto == null ? "" : ",\"visto\":" + visto,
                motivo == null ? "" : ",\"motivo\":\"" + motivo + "\"");
    }

    private static String lineaProducto(long productoId, String operacion, String cantidad, String visto, boolean usarInsumos) {
        return "{\"productoId\":%d,\"operacion\":\"%s\",\"cantidad\":%s%s,\"usarInsumos\":%s}".formatted(productoId, operacion,
                cantidad, visto == null ? "" : ",\"visto\":" + visto, usarInsumos);
    }

    @Test
    void un_lote_de_insumos_aplica_cada_linea_en_orden_en_una_transaccion() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long aceite = crearInsumo("Aceite", "MILILITRO");
        cargarStockInicial(queso, "1000");
        cargarStockInicial(tapas, "10");

        lote("insumos",
                lineaInsumo(queso, "EGRESO", "200", null, "Pizzas"),
                lineaInsumo(tapas, "AJUSTE", "12", "10", null),
                lineaInsumo(aceite, "INGRESO", "500.5", null, "Regalo"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].itemId").value(queso))
                .andExpect(jsonPath("$[0].cantidad").value(800.0))
                .andExpect(jsonPath("$[1].itemId").value(tapas))
                .andExpect(jsonPath("$[1].cantidad").value(12.0))
                .andExpect(jsonPath("$[2].itemId").value(aceite))
                .andExpect(jsonPath("$[2].cantidad").value(500.5));

        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(800.0));
        saldoDe("INSUMO", tapas).andExpect(jsonPath("$[0].cantidad").value(12.0));
        saldoDe("INSUMO", aceite).andExpect(jsonPath("$[0].cantidad").value(500.5));
        movimientos("INSUMO")
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.contenido[0].itemId").value(aceite))
                .andExpect(jsonPath("$.contenido[0].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("INGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(500.5))
                .andExpect(jsonPath("$.contenido[0].saldo").value(500.5))
                .andExpect(jsonPath("$.contenido[0].motivo").value("Regalo"))
                .andExpect(jsonPath("$.contenido[0].usuario").value(DUENIO_NOMBRE))
                .andExpect(jsonPath("$.contenido[1].itemId").value(tapas))
                .andExpect(jsonPath("$.contenido[1].tipo").value("INGRESO"))
                .andExpect(jsonPath("$.contenido[1].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[1].cantidad").value(2.0))
                .andExpect(jsonPath("$.contenido[1].saldo").value(12.0))
                .andExpect(jsonPath("$.contenido[1].motivo").value(nullValue()))
                .andExpect(jsonPath("$.contenido[2].itemId").value(queso))
                .andExpect(jsonPath("$.contenido[2].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[2].origen").value("EGRESO_MANUAL"))
                .andExpect(jsonPath("$.contenido[2].cantidad").value(-200.0))
                .andExpect(jsonPath("$.contenido[2].saldo").value(800.0))
                .andExpect(jsonPath("$.contenido[2].motivo").value("Pizzas"));
    }

    @Test
    void si_la_ultima_linea_falla_no_se_guarda_ninguna() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStockInicial(queso, "1000");
        cargarStockInicial(tapas, "10");
        String antes = estado();

        problema(lote("insumos",
                        lineaInsumo(queso, "INGRESO", "500", null, null),
                        lineaInsumo(tapas, "EGRESO", "11", null, null))
                        .andExpect(status().isConflict()),
                "Línea 2: No hay stock suficiente de 'Tapas': hay 10 u y se quieren egresar 11 u");
        problema(lote("insumos",
                        lineaInsumo(queso, "EGRESO", "500", null, null),
                        lineaInsumo(tapas, "AJUSTE", "3", "9", null))
                        .andExpect(status().isConflict()),
                "Línea 2: El stock de 'Tapas' cambió mientras lo editabas: ahora hay 10 u. Revisá el número y volvé a intentar.");
        problema(lote("insumos",
                        lineaInsumo(queso, "EGRESO", "500", null, null),
                        lineaInsumo(999_999, "INGRESO", "3", null, null))
                        .andExpect(status().isNotFound()),
                "Línea 2: No existe el insumo 999999");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void las_lineas_de_un_lote_se_validan_segun_su_tipo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStockInicial(queso, "1000");
        String antes = estado();

        problema(lote("insumos", lineaInsumo(queso, "INGRESO", "5", null, null), lineaInsumo(queso, "EGRESO", "1", null, null))
                .andExpect(status().isBadRequest()), "Línea 2: El ítem ya está en la línea 1");
        problema(lote("insumos", lineaInsumo(tapas, "AJUSTE", "5", null, null))
                .andExpect(status().isBadRequest()), "Línea 1: Falta el stock que estabas viendo");
        problema(lote("insumos", lineaInsumo(tapas, "AJUSTE", "5", "0", "Conteo"))
                .andExpect(status().isBadRequest()), "Línea 1: El motivo solo se carga en ingresos y egresos");
        problema(lote("insumos", lineaInsumo(queso, "EGRESO", "0", null, null))
                .andExpect(status().isBadRequest()), "Línea 1: La cantidad debe ser mayor a cero");
        lote("insumos", lineaInsumo(queso, "EGRESO", "-1", null, null)).andExpect(status().isBadRequest());
        lote("insumos", lineaInsumo(queso, "OTRO", "1", null, null)).andExpect(status().isBadRequest());
        lote("insumos", lineaInsumo(queso, "EGRESO", "1", null, "x".repeat(201))).andExpect(status().isBadRequest());
        lote("insumos").andExpect(status().isBadRequest());
        String[] cientoUna = new String[101];
        for (int i = 0; i < cientoUna.length; i++) {
            cientoUna[i] = lineaInsumo(1_000_000 + i, "INGRESO", "1", null, null);
        }
        lote("insumos", cientoUna).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void un_lote_de_empanadas_mezcla_tipos_y_el_tilde_gasta_insumos() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "1000");
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");
        long verdura = crearProducto("Verdura");
        definirReceta(carne, 1, ing(queso, "100"));
        definirReceta(pollo, 1, ing(queso, "50"));
        definirReceta(verdura, 1, ing(queso, "10"));
        ingresarEmpanadas(verdura, "10", false).andExpect(status().isCreated());

        lote("productos",
                lineaProducto(carne, "INGRESO", "3", null, true),
                lineaProducto(pollo, "INGRESO", "4", null, true),
                lineaProducto(verdura, "AJUSTE", "7", "10", false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].itemId").value(carne))
                .andExpect(jsonPath("$[0].cantidad").value(3.0))
                .andExpect(jsonPath("$[1].itemId").value(pollo))
                .andExpect(jsonPath("$[1].cantidad").value(4.0))
                .andExpect(jsonPath("$[2].itemId").value(verdura))
                .andExpect(jsonPath("$[2].cantidad").value(7.0));

        // 1000 − 300 − 200: the second line saw what the first one left.
        saldoDe("INSUMO", queso).andExpect(jsonPath("$[0].cantidad").value(500.0));
        movimientosDe("INSUMO", queso)
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[0].origen").value("CONSUMO_PRODUCCION"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-200.0))
                .andExpect(jsonPath("$.contenido[0].saldo").value(500.0))
                .andExpect(jsonPath("$.contenido[0].motivo").value("4 × Pollo"))
                .andExpect(jsonPath("$.contenido[1].cantidad").value(-300.0))
                .andExpect(jsonPath("$.contenido[1].saldo").value(700.0))
                .andExpect(jsonPath("$.contenido[1].motivo").value("3 × Carne"));
        movimientos("PRODUCTO")
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.contenido[0].itemId").value(verdura))
                .andExpect(jsonPath("$.contenido[0].tipo").value("EGRESO"))
                .andExpect(jsonPath("$.contenido[0].origen").value("AJUSTE"))
                .andExpect(jsonPath("$.contenido[0].cantidad").value(-3.0))
                .andExpect(jsonPath("$.contenido[1].itemId").value(pollo))
                .andExpect(jsonPath("$.contenido[1].origen").value("PRODUCCION"))
                .andExpect(jsonPath("$.contenido[2].itemId").value(carne))
                .andExpect(jsonPath("$.contenido[2].origen").value("PRODUCCION"));
    }

    @Test
    void dos_lineas_con_el_tilde_que_agotan_un_insumo_compartido_no_guardan_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        cargarStockInicial(queso, "500");
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");
        definirReceta(carne, 1, ing(queso, "100"));
        definirReceta(pollo, 1, ing(queso, "100"));
        String antes = estado();

        // Each line alone fits (300 g and 300 g of 500 g); together they do not.
        problema(lote("productos",
                        lineaProducto(carne, "INGRESO", "3", null, true),
                        lineaProducto(pollo, "INGRESO", "3", null, true))
                        .andExpect(status().isConflict()),
                "Línea 2: No alcanzan los insumos para 3 × Pollo: Queso (se necesitan 300 g, hay 200 g). "
                        + "Si querés cargarlas igual, destildá \"Usar insumos actuales\".");

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void un_lote_de_empanadas_respeta_las_reglas_de_cada_linea() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long carne = crearProducto("Carne");
        long sinReceta = crearProducto("Humita");
        definirReceta(carne, 1, ing(queso, "100"));
        String antes = estado();

        problema(lote("productos", lineaProducto(carne, "INGRESO", "2", null, false),
                        lineaProducto(sinReceta, "INGRESO", "2", null, false)).andExpect(status().isConflict()),
                "Línea 2: No se puede agregar stock a un producto sin receta ('Humita')");
        problema(lote("productos", lineaProducto(carne, "INGRESO", "2", null, false),
                        lineaProducto(sinReceta, "AJUSTE", "2", "0", false)).andExpect(status().isConflict()),
                "Línea 2: No se puede agregar stock a un producto sin receta ('Humita')");
        problema(lote("productos", lineaProducto(carne, "INGRESO", "1.5", null, false)).andExpect(status().isBadRequest()),
                "Línea 1: La cantidad de empanadas debe ser un número entero");
        problema(lote("productos", lineaProducto(carne, "EGRESO", "1", null, true)).andExpect(status().isBadRequest()),
                "Línea 1: \"Usar insumos actuales\" solo aplica a ingresos");
        problema(lote("productos", lineaProducto(carne, "INGRESO", "2", null, false),
                        lineaProducto(carne, "EGRESO", "1", null, false)).andExpect(status().isBadRequest()),
                "Línea 2: El ítem ya está en la línea 1");
        problema(lote("productos", lineaProducto(999_999, "INGRESO", "2", null, false)).andExpect(status().isNotFound()),
                "Línea 1: No existe el producto 999999");

        assertThat(estado()).isEqualTo(antes);
    }

    // ---------- S18 item 18: @CantidadStock keeps the contract ----------

    /**
     * The quantities moved to the composed {@code @CantidadStock} must stay required in the OpenAPI
     * contract (openapi-typescript generates the frontend types from it), and the 400s stay 400s.
     */
    @Test
    void las_cantidades_con_cantidad_stock_siguen_siendo_requeridas_y_validadas() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.AjusteRequest.required", containsInAnyOrder("contado", "visto")))
                .andExpect(jsonPath("$.components.schemas.EgresoRequest.required", containsInAnyOrder("cantidad")))
                .andExpect(jsonPath("$.components.schemas.IngresoInsumoRequest.required", containsInAnyOrder("cantidad")))
                .andExpect(jsonPath("$.components.schemas.IngresoProductoRequest.required",
                        containsInAnyOrder("cantidad", "usarInsumos")))
                .andExpect(jsonPath("$.components.schemas.LineaInsumoRequest.required",
                        containsInAnyOrder("insumoId", "operacion", "cantidad")))
                .andExpect(jsonPath("$.components.schemas.LineaProductoRequest.required",
                        containsInAnyOrder("productoId", "operacion", "cantidad")));

        long queso = crearInsumo("Queso", "GRAMO");
        String antes = estado();
        json(put("/api/stock/insumos/{id}", queso), "{\"visto\":0}").andExpect(status().isBadRequest());
        json(put("/api/stock/insumos/{id}", queso), "{\"contado\":1}").andExpect(status().isBadRequest());
        ajustar("insumos", queso, "1.00001", "0").andExpect(status().isBadRequest());
        ingresarInsumo(queso, "1.00001", null).andExpect(status().isBadRequest());
        json(post("/api/stock/insumos/{id}/ingresos", queso), "{}").andExpect(status().isBadRequest());
        lote("insumos", lineaInsumo(queso, "INGRESO", "1.00001", null, null)).andExpect(status().isBadRequest());
        assertThat(estado()).isEqualTo(antes);
    }

    // ---------- security ----------

    @Test
    void empleado_recibe_403_y_no_cambia_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long carne = crearProducto("Carne");
        definirReceta(carne, 1, ing(queso, "100"));
        cargarStockInicial(queso, "1000");
        String antes = estado();

        mvc.perform(get("/api/stock/saldos").param("tipo", "INSUMO").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(post("/api/stock/insumos/{id}/egresos", queso).with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":10}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/stock/insumos/{id}", queso).with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contado\":10,\"visto\":1000}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/stock/productos/{id}/ingresos", carne).with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":1,\"usarInsumos\":false}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/stock/insumos/{id}/ingresos", queso).with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/stock/insumos/movimientos").with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\":[" + lineaInsumo(queso, "INGRESO", "1", null, null) + "]}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/stock/productos/movimientos").with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\":[" + lineaProducto(carne, "INGRESO", "1", null, false) + "]}"))
                .andExpect(status().isForbidden());

        assertThat(estado()).isEqualTo(antes);
    }

    @Test
    void anonimo_recibe_401() throws Exception {
        mvc.perform(get("/api/stock/saldos").param("tipo", "INSUMO")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO")).andExpect(status().isUnauthorized());
    }
}
