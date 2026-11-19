package com.sanmartin.empanadas_backend.shared.idempotencia;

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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * S18 item 16: "si una persona apreta 15 veces el boton de guardar compra igualmente se deberia
 * mandar una unica compra". Effects are read back through the API (purchases list, balances,
 * movements); the key table is only touched to age a key (24 h) and to check the cleanup.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class IdempotenciaApiTest {

    private static final String DUENIO_EMAIL = "duenio@idempotencia.test";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));
    private static final String CLAVE = "Idempotency-Key";

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transacciones;
    @Autowired LimpiezaIdempotencia limpieza;

    private final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");

    @BeforeEach
    void setUp() {
        limpiar();
        Usuario u = new Usuario();
        u.setNombre("Dueño");
        u.setEmail(DUENIO_EMAIL);
        u.setPasswordHash("unused");
        u.setRol(Rol.DUENIO);
        usuarios.save(u);
    }

    @AfterEach
    void tearDown() {
        limpiar();
    }

    private void limpiar() {
        jdbc.update("DELETE FROM idempotencia");
        jdbc.update("DELETE FROM movimiento_stock");
        jdbc.update("DELETE FROM saldo_stock");
        jdbc.update("DELETE FROM producto");
        jdbc.update("DELETE FROM compra_item");
        jdbc.update("DELETE FROM compra");
        jdbc.update("DELETE FROM insumo");
        usuarios.findByEmail(DUENIO_EMAIL).ifPresent(usuarios::delete);
    }

    // ---------- helpers ----------

    /** Real double-submit CSRF (see AbastecimientoApiTest for why not SecurityMockMvc's csrf()). */
    private RequestPostProcessor csrf() {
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

    /** Sends {@code body} with the given key; {@code clave} null = no header at all. */
    private ResultActions enviar(MockHttpServletRequestBuilder request, String clave, String body) throws Exception {
        request = request.with(duenio).with(csrf());
        if (clave != null) {
            request = request.header(CLAVE, clave);
        }
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }

    private static String nueva() {
        return UUID.randomUUID().toString();
    }

    private static long leerLong(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    private long crearInsumo(String nombre) throws Exception {
        return leerLong(enviar(post("/api/insumos"), nueva(), "{\"nombre\":\"%s\",\"unidadBase\":\"GRAMO\"}".formatted(nombre))
                .andExpect(status().isCreated()), "$.id");
    }

    private static String compra(long insumoId, String kilos) {
        return """
                {"fecha":"%s","proveedor":"Mayorista","items":[
                  {"insumoId":%d,"cantidad":%s,"unidad":"KILOGRAMO","costoCentavos":1000000}]}
                """.formatted(HOY, insumoId, kilos);
    }

    private long comprasRegistradas() throws Exception {
        return leerLong(mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio)).andExpect(status().isOk()),
                "$.total");
    }

    private long movimientosDeInsumos() throws Exception {
        return leerLong(mvc.perform(get("/api/stock/movimientos").param("tipo", "INSUMO").with(duenio))
                .andExpect(status().isOk()), "$.total");
    }

    private String saldos() throws Exception {
        return mvc.perform(get("/api/stock/saldos").param("tipo", "INSUMO").with(duenio)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static void mismaRespuesta(MockHttpServletResponse primera, MockHttpServletResponse segunda) throws Exception {
        assertThat(segunda.getStatus()).isEqualTo(primera.getStatus());
        assertThat(segunda.getContentAsString()).isEqualTo(primera.getContentAsString());
    }

    private static ResultActions problema(ResultActions result, int status, String detail) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(detail));
    }

    // ---------- the same submission twice ----------

    @Test
    void la_misma_compra_enviada_dos_veces_con_la_misma_clave_se_registra_una_vez() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();

        MockHttpServletResponse primera = enviar(post("/api/compras"), clave, compra(queso, "5"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        MockHttpServletResponse segunda = enviar(post("/api/compras"), clave, compra(queso, "5"))
                .andReturn().getResponse();

        mismaRespuesta(primera, segunda);
        assertThat(segunda.getStatus()).isEqualTo(201);
        assertThat(comprasRegistradas()).isEqualTo(1);
        assertThat(movimientosDeInsumos()).isEqualTo(1);
        assertThat(saldos()).contains("5000");
    }

    /** L25 "Si normaliza": 5, 5.0 and 5.00 are the same number, so the same submission. */
    @Test
    void la_misma_cantidad_escrita_con_otros_decimales_es_el_mismo_envio() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();

        MockHttpServletResponse primera = enviar(post("/api/compras"), clave, compra(queso, "5"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        MockHttpServletResponse conUnDecimal = enviar(post("/api/compras"), clave, compra(queso, "5.0"))
                .andReturn().getResponse();
        MockHttpServletResponse conDosDecimales = enviar(post("/api/compras"), clave, compra(queso, "5.00"))
                .andReturn().getResponse();

        mismaRespuesta(primera, conUnDecimal);
        mismaRespuesta(primera, conDosDecimales);
        assertThat(comprasRegistradas()).isEqualTo(1);
        assertThat(movimientosDeInsumos()).isEqualTo(1);
        assertThat(saldos()).contains("5000");
    }

    @Test
    void la_misma_clave_con_otra_cantidad_sigue_siendo_422_aunque_se_normalicen_los_decimales() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();
        enviar(post("/api/compras"), clave, compra(queso, "5")).andExpect(status().isCreated());

        problema(enviar(post("/api/compras"), clave, compra(queso, "6")), 422,
                "La clave de idempotencia ya se usó para otro pedido");
        problema(enviar(post("/api/compras"), clave, compra(queso, "6.0")), 422,
                "La clave de idempotencia ya se usó para otro pedido");

        assertThat(comprasRegistradas()).isEqualTo(1);
        assertThat(movimientosDeInsumos()).isEqualTo(1);
        assertThat(saldos()).contains("5000").doesNotContain("6000");
    }

    /** "El 5.0 y 5 es lo mismo pero 6.3 y 6 no lo son": only trailing zeros go, nothing is rounded. */
    @Test
    void la_misma_clave_con_6_y_despues_6_3_es_422_y_no_crea_nada() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();
        enviar(post("/api/compras"), clave, compra(queso, "6")).andExpect(status().isCreated());

        problema(enviar(post("/api/compras"), clave, compra(queso, "6.3")), 422,
                "La clave de idempotencia ya se usó para otro pedido");

        assertThat(comprasRegistradas()).isEqualTo(1);
        assertThat(movimientosDeInsumos()).isEqualTo(1);
        assertThat(saldos()).contains("6000").doesNotContain("6300");
    }

    @Test
    void dos_envios_simultaneos_con_la_misma_clave_registran_una_compra_y_responden_lo_mismo() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            // The test holds the supply's row lock, so whichever request takes the key first waits on
            // it while the other one waits on the key: both are really in flight at the same time.
            List<Future<MockHttpServletResponse>> respuestas = new TransactionTemplate(transacciones).execute(tx -> {
                jdbc.queryForObject("SELECT id FROM insumo WHERE id = ? FOR UPDATE", Long.class, queso);
                List<Future<MockHttpServletResponse>> enCurso = List.of(
                        hilos.submit(() -> enviar(post("/api/compras"), clave, compra(queso, "5")).andReturn().getResponse()),
                        hilos.submit(() -> enviar(post("/api/compras"), clave, compra(queso, "5")).andReturn().getResponse()));
                esperarBloqueados(2);
                return enCurso;
            });
            MockHttpServletResponse a = respuestas.get(0).get(30, TimeUnit.SECONDS);
            MockHttpServletResponse b = respuestas.get(1).get(30, TimeUnit.SECONDS);

            assertThat(a.getStatus()).isEqualTo(201);
            mismaRespuesta(a, b);
            assertThat(comprasRegistradas()).isEqualTo(1);
            assertThat(movimientosDeInsumos()).isEqualTo(1);
        } finally {
            hilos.shutdownNow();
        }
    }

    /** Waits until {@code cuantas} other sessions are blocked on a lock (row or unique index). */
    private void esperarBloqueados(int cuantas) {
        long limite = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < limite) {
            Integer bloqueadas = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                    WHERE datname = current_database() AND wait_event_type = 'Lock'
                    """, Integer.class);
            if (bloqueadas != null && bloqueadas >= cuantas) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        throw new AssertionError("the two requests never blocked at the same time");
    }

    @Test
    void la_misma_clave_con_otro_cuerpo_u_otro_endpoint_es_422_y_no_crea_nada() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();
        enviar(post("/api/compras"), clave, compra(queso, "5")).andExpect(status().isCreated());

        problema(enviar(post("/api/compras"), clave, compra(queso, "7")), 422,
                "La clave de idempotencia ya se usó para otro pedido");
        problema(enviar(post("/api/stock/insumos/{id}/egresos", queso), clave, "{\"cantidad\":1}"), 422,
                "La clave de idempotencia ya se usó para otro pedido");

        assertThat(comprasRegistradas()).isEqualTo(1);
        assertThat(movimientosDeInsumos()).isEqualTo(1);
    }

    @Test
    void la_misma_clave_para_otra_compra_del_mismo_endpoint_es_422() throws Exception {
        long queso = crearInsumo("Queso");
        long una = leerLong(enviar(post("/api/compras"), nueva(), compra(queso, "5")), "$.id");
        long otra = leerLong(enviar(post("/api/compras"), nueva(), compra(queso, "5")), "$.id");
        String clave = nueva();
        enviar(post("/api/compras/{id}/anular", una), clave, null).andExpect(status().isNoContent());

        problema(enviar(post("/api/compras/{id}/anular", otra), clave, null), 422,
                "La clave de idempotencia ya se usó para otro pedido");
        mvc.perform(get("/api/compras/{id}", otra).with(duenio)).andExpect(jsonPath("$.anulada").value(false));
    }

    @Test
    void sin_encabezado_o_con_una_clave_que_no_es_uuid_es_400_y_no_crea_nada() throws Exception {
        long queso = crearInsumo("Queso");

        problema(enviar(post("/api/compras"), null, compra(queso, "5")), 400, "Falta el encabezado Idempotency-Key");
        problema(enviar(post("/api/compras"), "compra-1", compra(queso, "5")), 400,
                "El encabezado Idempotency-Key debe ser un UUID");

        assertThat(comprasRegistradas()).isZero();
        assertThat(movimientosDeInsumos()).isZero();
    }

    @Test
    void cada_comando_que_crea_o_mueve_algo_exige_la_clave() throws Exception {
        long queso = crearInsumo("Queso");
        long compraId = leerLong(enviar(post("/api/compras"), nueva(), compra(queso, "5")), "$.id");
        long carne = leerLong(enviar(post("/api/productos"), nueva(), "{\"nombre\":\"Carne\"}"), "$.id");
        String egreso = "{\"cantidad\":1}";
        String ajuste = "{\"contado\":1,\"visto\":0}";
        List<MockHttpServletRequestBuilder> sinClave = List.of(
                post("/api/compras"), post("/api/compras/{id}/corregir", compraId), post("/api/compras/{id}/anular", compraId),
                post("/api/insumos"), post("/api/insumos/{id}/desactivar", queso), post("/api/insumos/{id}/reactivar", queso),
                post("/api/productos"), post("/api/productos/{id}/desactivar", carne), post("/api/productos/{id}/reactivar", carne),
                post("/api/stock/insumos/movimientos"), post("/api/stock/productos/movimientos"),
                post("/api/stock/insumos/{id}/ingresos", queso), post("/api/stock/insumos/{id}/egresos", queso),
                post("/api/stock/productos/{id}/ingresos", carne), post("/api/stock/productos/{id}/egresos", carne),
                put("/api/stock/insumos/{id}", queso), put("/api/stock/productos/{id}", carne));
        List<String> cuerpos = List.of(
                compra(queso, "1"), compra(queso, "1"), "",
                "{\"nombre\":\"Harina\",\"unidadBase\":\"GRAMO\"}", "", "",
                "{\"nombre\":\"Jamón\"}", "", "",
                "{\"lineas\":[{\"insumoId\":%d,\"operacion\":\"INGRESO\",\"cantidad\":1}]}".formatted(queso),
                "{\"lineas\":[{\"productoId\":%d,\"operacion\":\"EGRESO\",\"cantidad\":1,\"usarInsumos\":false}]}".formatted(carne),
                egreso, egreso, "{\"cantidad\":1,\"usarInsumos\":false}", egreso, ajuste, ajuste);
        String antes = comprasRegistradas() + "/" + movimientosDeInsumos() + "/" + saldos();

        for (int i = 0; i < sinClave.size(); i++) {
            problema(enviar(sinClave.get(i), null, cuerpos.get(i).isEmpty() ? null : cuerpos.get(i)), 400,
                    "Falta el encabezado Idempotency-Key");
        }

        assertThat(comprasRegistradas() + "/" + movimientosDeInsumos() + "/" + saldos()).isEqualTo(antes);
        mvc.perform(get("/api/insumos").with(duenio)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void el_mismo_cuerpo_con_otra_clave_es_otra_compra() throws Exception {
        long queso = crearInsumo("Queso");

        enviar(post("/api/compras"), nueva(), compra(queso, "5")).andExpect(status().isCreated());
        enviar(post("/api/compras"), nueva(), compra(queso, "5")).andExpect(status().isCreated());

        assertThat(comprasRegistradas()).isEqualTo(2);
        assertThat(movimientosDeInsumos()).isEqualTo(2);
    }

    // ---------- errors are not stored ----------

    @Test
    void un_primer_intento_fallido_no_guarda_la_clave_y_el_reintento_se_ejecuta() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();

        enviar(post("/api/stock/insumos/{id}/egresos", queso), clave, "{\"cantidad\":300}")
                .andExpect(status().isConflict());
        enviar(post("/api/stock/insumos/{id}/ingresos", queso), nueva(), "{\"cantidad\":500}")
                .andExpect(status().isCreated());
        enviar(post("/api/stock/insumos/{id}/egresos", queso), clave, "{\"cantidad\":300}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(200));

        assertThat(movimientosDeInsumos()).isEqualTo(2);
    }

    // ---------- replays of every kind of answer ----------

    @Test
    void repetir_una_anulacion_responde_204_otra_vez_sin_anular_dos_veces() throws Exception {
        long queso = crearInsumo("Queso");
        long compraId = leerLong(enviar(post("/api/compras"), nueva(), compra(queso, "5")), "$.id");
        String clave = nueva();

        enviar(post("/api/compras/{id}/anular", compraId), clave, null).andExpect(status().isNoContent());
        enviar(post("/api/compras/{id}/anular", compraId), clave, null)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(movimientosDeInsumos()).isEqualTo(2);
        assertThat(saldos()).contains("\"cantidad\":0");
    }

    @Test
    void repetir_un_lote_de_stock_responde_lo_mismo_y_mueve_una_sola_vez() throws Exception {
        long queso = crearInsumo("Queso");
        long harina = crearInsumo("Harina");
        String lote = "{\"lineas\":[{\"insumoId\":%d,\"operacion\":\"INGRESO\",\"cantidad\":100},"
                .formatted(queso) + "{\"insumoId\":%d,\"operacion\":\"INGRESO\",\"cantidad\":40}]}".formatted(harina);
        String clave = nueva();

        MockHttpServletResponse primera = enviar(post("/api/stock/insumos/movimientos"), clave, lote)
                .andExpect(status().isCreated()).andReturn().getResponse();
        String saldosTrasPrimera = saldos();
        MockHttpServletResponse segunda = enviar(post("/api/stock/insumos/movimientos"), clave, lote)
                .andReturn().getResponse();

        mismaRespuesta(primera, segunda);
        assertThat(saldos()).isEqualTo(saldosTrasPrimera);
        assertThat(movimientosDeInsumos()).isEqualTo(2);
    }

    @Test
    void repetir_un_ajuste_responde_lo_mismo_sin_un_falso_409() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();

        MockHttpServletResponse primera = enviar(put("/api/stock/insumos/{id}", queso), clave, "{\"contado\":800,\"visto\":0}")
                .andExpect(status().isOk()).andReturn().getResponse();
        MockHttpServletResponse segunda = enviar(put("/api/stock/insumos/{id}", queso), clave, "{\"contado\":800,\"visto\":0}")
                .andReturn().getResponse();

        mismaRespuesta(primera, segunda);
        assertThat(movimientosDeInsumos()).isEqualTo(1);
    }

    @Test
    void repetir_el_alta_de_un_insumo_o_un_producto_devuelve_el_mismo_creado() throws Exception {
        String claveInsumo = nueva();
        String claveProducto = nueva();
        String insumo = "{\"nombre\":\"Queso\",\"unidadBase\":\"GRAMO\"}";

        MockHttpServletResponse a = enviar(post("/api/insumos"), claveInsumo, insumo).andExpect(status().isCreated())
                .andReturn().getResponse();
        mismaRespuesta(a, enviar(post("/api/insumos"), claveInsumo, insumo).andReturn().getResponse());
        MockHttpServletResponse b = enviar(post("/api/productos"), claveProducto, "{\"nombre\":\"Carne\"}")
                .andExpect(status().isCreated()).andReturn().getResponse();
        mismaRespuesta(b, enviar(post("/api/productos"), claveProducto, "{\"nombre\":\"Carne\"}").andReturn().getResponse());

        mvc.perform(get("/api/insumos").with(duenio)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/productos").with(duenio)).andExpect(jsonPath("$.total").value(1));
    }

    // ---------- contract ----------

    /** The frontend's types come from the contract: the header must be there, required, only where it applies. */
    @Test
    void el_contrato_openapi_declara_el_encabezado_requerido_solo_en_los_comandos() throws Exception {
        String clave = "[?(@.name == 'Idempotency-Key' && @.in == 'header' && @.required == true)]";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/compras'].post.parameters" + clave).exists())
                .andExpect(jsonPath("$.paths['/api/compras/{id}/anular'].post.parameters" + clave).exists())
                .andExpect(jsonPath("$.paths['/api/stock/insumos/{id}'].put.parameters" + clave).exists())
                .andExpect(jsonPath("$.paths['/api/stock/productos/movimientos'].post.parameters" + clave).exists())
                .andExpect(jsonPath("$.paths['/api/compras'].get.parameters" + clave).isEmpty())
                .andExpect(jsonPath("$.paths['/api/insumos/{id}'].put.parameters" + clave).doesNotExist());
    }

    // ---------- 24 hours ----------

    @Test
    void una_clave_de_mas_de_24_horas_vale_como_nueva() throws Exception {
        long queso = crearInsumo("Queso");
        String clave = nueva();
        enviar(post("/api/compras"), clave, compra(queso, "5")).andExpect(status().isCreated());

        jdbc.update("UPDATE idempotencia SET creada_en = creada_en - interval '25 hours' WHERE clave = ?::uuid", clave);
        enviar(post("/api/compras"), clave, compra(queso, "7")).andExpect(status().isCreated());

        assertThat(comprasRegistradas()).isEqualTo(2);
    }

    @Test
    void la_limpieza_borra_solo_las_claves_vencidas() throws Exception {
        long queso = crearInsumo("Queso");
        String vieja = nueva();
        String reciente = nueva();
        enviar(post("/api/compras"), vieja, compra(queso, "5")).andExpect(status().isCreated());
        enviar(post("/api/compras"), reciente, compra(queso, "5")).andExpect(status().isCreated());
        jdbc.update("UPDATE idempotencia SET creada_en = creada_en - interval '25 hours' WHERE clave = ?::uuid", vieja);

        limpieza.limpiar();

        assertThat(jdbc.queryForList("SELECT clave::text FROM idempotencia WHERE clave IN (?::uuid, ?::uuid)",
                String.class, vieja, reciente)).containsExactly(reciente);
    }
}
