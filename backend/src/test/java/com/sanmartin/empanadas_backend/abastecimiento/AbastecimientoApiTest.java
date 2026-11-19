package com.sanmartin.empanadas_backend.abastecimiento;

import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import jakarta.servlet.http.Cookie;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AbastecimientoApiTest {

    private static final String DUENIO_EMAIL = "duenio@abastecimiento.test";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;

    private final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    private final RequestPostProcessor empleado = user("empleado@abastecimiento.test").roles("EMPLEADO");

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
    void limpiar() {
        // compra references usuario: clean our rows so other test classes can delete users.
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

    /**
     * Real double-submit CSRF (cookie + header), like the browser does.
     * Not SecurityMockMvcRequestPostProcessors.csrf(): it permanently wraps the
     * CsrfTokenRepository of the shared context and breaks AuthFlowTest afterwards.
     */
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

    private long crearInsumo(String nombre, String unidadBase) throws Exception {
        String body = mvc.perform(post("/api/insumos").with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"%s\",\"unidadBase\":\"%s\"}".formatted(nombre, unidadBase)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions comprar(String json) throws Exception {
        return mvc.perform(post("/api/compras").with(duenio).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String compra(LocalDate fecha, long insumoId, String cantidad, String unidad, long costoCentavos) {
        return """
                {"fecha":"%s","proveedor":"Mayorista","items":[
                  {"insumoId":%d,"cantidad":%s,"unidad":"%s","costoCentavos":%d}]}
                """.formatted(fecha, insumoId, cantidad, unidad, costoCentavos);
    }

    private long idDe(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private ResultActions insumos() throws Exception {
        return mvc.perform(get("/api/insumos").with(duenio)).andExpect(status().isOk());
    }

    private void assertSinCompras() throws Exception {
        mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    // ---------- S9: security ----------

    @Test
    void anonimo_recibe_401() throws Exception {
        mvc.perform(get("/api/insumos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/compras")).andExpect(status().isUnauthorized());
    }

    @Test
    void empleado_recibe_403() throws Exception {
        mvc.perform(get("/api/insumos").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(get("/api/compras").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(post("/api/insumos").with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Queso\",\"unidadBase\":\"GRAMO\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void empleado_no_puede_registrar_ni_anular_compras() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long id = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));

        mvc.perform(post("/api/compras").with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(compra(HOY, queso, "1", "KILOGRAMO", 2_000_000)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/compras/{id}/anular", id).with(empleado).with(csrf()).with(nuevaClave()))
                .andExpect(status().isForbidden());

        // nothing changed: one valid purchase, original cost
        mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio))
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].anulada").value(false));
        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0));
    }

    // ---------- S1 / S8: supplies ----------

    @Test
    void insumo_nuevo_no_tiene_costo_hasta_la_primera_compra() throws Exception {
        crearInsumo("Queso", "GRAMO");

        insumos().andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nombre").value("Queso"))
                .andExpect(jsonPath("$[0].unidadBase").value("GRAMO"))
                .andExpect(jsonPath("$[0].costoUnitario").value(nullValue()));
    }

    @Test
    void nombre_duplicado_sin_importar_mayusculas_devuelve_409() throws Exception {
        crearInsumo("Queso", "GRAMO");

        mvc.perform(post("/api/insumos").with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"QUESO\",\"unidadBase\":\"GRAMO\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        insumos().andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void nombre_vacio_devuelve_400() throws Exception {
        mvc.perform(post("/api/insumos").with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"  \",\"unidadBase\":\"GRAMO\"}"))
                .andExpect(status().isBadRequest());
        insumos().andExpect(jsonPath("$", hasSize(0)));
    }

    // ---------- S3 / S4: the user's examples ----------

    @Test
    void un_kilo_de_queso_a_10000_pesos_deja_el_gramo_a_10_pesos() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");

        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origen").value("MANUAL"))
                .andExpect(jsonPath("$.anulada").value(false))
                .andExpect(jsonPath("$.items[0].cantidad").value(1000.0));

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0))
                .andExpect(jsonPath("$[0].costoActualizadoEn").isNotEmpty());
    }

    @Test
    void quince_tapas_a_15000_pesos_dejan_la_unidad_a_1000_pesos() throws Exception {
        long tapas = crearInsumo("Tapas", "UNIDAD");

        comprar(compra(HOY, tapas, "15", "UNIDAD", 1_500_000)).andExpect(status().isCreated());

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(100000.0));
    }

    @Test
    void una_compra_con_varios_insumos_actualiza_cada_uno() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");

        comprar("""
                {"fecha":"%s","items":[
                  {"insumoId":%d,"cantidad":1,"unidad":"KILOGRAMO","costoCentavos":1000000},
                  {"insumoId":%d,"cantidad":15,"unidad":"UNIDAD","costoCentavos":1500000}]}
                """.formatted(HOY, queso, tapas))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalCentavos").value(2_500_000))
                .andExpect(jsonPath("$.items", hasSize(2)));

        // ordered by name: Queso, Tapas
        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0))
                .andExpect(jsonPath("$[1].costoUnitario").value(100000.0));
    }

    // ---------- S5: old ticket ----------

    @Test
    void cargar_un_ticket_viejo_no_pisa_el_costo_de_una_compra_mas_nueva() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_300_000)).andExpect(status().isCreated());

        comprar(compra(HOY.minusDays(3), queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1300.0));
    }

    // ---------- S6: voiding ----------

    @Test
    void anular_la_ultima_compra_vuelve_al_costo_anterior() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY.minusDays(3), queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());
        long nueva = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_300_000)).andExpect(status().isCreated()));

        mvc.perform(post("/api/compras/{id}/anular", nueva).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0));
        mvc.perform(get("/api/compras").param("estado", "ANULADAS").with(duenio))
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].id").value(nueva))
                .andExpect(jsonPath("$.contenido[0].anulada").value(true));
    }

    @Test
    void anular_la_unica_compra_deja_el_insumo_sin_costo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long unica = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));

        mvc.perform(post("/api/compras/{id}/anular", unica).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(nullValue()))
                .andExpect(jsonPath("$[0].costoActualizadoEn").value(nullValue()));
    }

    @Test
    void anular_dos_veces_devuelve_409() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long id = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));
        mvc.perform(post("/api/compras/{id}/anular", id).with(duenio).with(csrf()).with(nuevaClave())).andExpect(status().isNoContent());

        mvc.perform(post("/api/compras/{id}/anular", id).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void anular_una_compra_inexistente_devuelve_404() throws Exception {
        mvc.perform(post("/api/compras/{id}/anular", 999_999).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNotFound());
    }

    // ---------- S12: correcting a purchase ----------

    private ResultActions corregir(long id, String json) throws Exception {
        return mvc.perform(post("/api/compras/{id}/corregir", id).with(duenio).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void corregir_anula_la_original_y_registra_el_reemplazo_con_su_costo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long original = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 100_000)).andExpect(status().isCreated()));

        long nueva = idDe(corregir(original, compra(HOY, queso, "1", "KILOGRAMO", 1_000_000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.anulada").value(false)));

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0));
        // For the user it is one purchase: the replaced version never shows up, not even with every status.
        mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio))
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].id").value(nueva))
                .andExpect(jsonPath("$.contenido[0].anulada").value(false));
    }

    private long codigoDe(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.codigo")).longValue();
    }

    @Test
    void las_compras_nuevas_reciben_codigos_correlativos() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long primera = codigoDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));
        long segunda = codigoDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_100_000)).andExpect(status().isCreated()));

        assertThat(segunda).isEqualTo(primera + 1);
    }

    @Test
    void editar_conserva_el_codigo_aunque_cambie_el_id() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        ResultActions alta = comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());
        long idOriginal = idDe(alta);
        long codigo = codigoDe(alta);

        ResultActions v2 = corregir(idOriginal, compra(HOY, queso, "1", "KILOGRAMO", 1_100_000)).andExpect(status().isCreated());
        ResultActions v3 = corregir(idDe(v2), compra(HOY, queso, "1", "KILOGRAMO", 1_200_000)).andExpect(status().isCreated());

        assertThat(codigoDe(v2)).isEqualTo(codigo);
        assertThat(codigoDe(v3)).isEqualTo(codigo);
        assertThat(idDe(v3)).isNotEqualTo(idOriginal);

        // The next new purchase does not reuse that code: edits never consume a sequence value.
        long siguiente = codigoDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 900_000)).andExpect(status().isCreated()));
        assertThat(siguiente).isEqualTo(codigo + 1);
    }

    @Test
    void se_puede_corregir_varias_veces_formando_una_cadena() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long v1 = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));
        long v2 = idDe(corregir(v1, compra(HOY, queso, "1", "KILOGRAMO", 100_000)).andExpect(status().isCreated()));

        corregir(v2, compra(HOY, queso, "1", "KILOGRAMO", 1_100_000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.anulada").value(false));

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1100.0));
    }

    @Test
    void corregir_una_compra_ya_anulada_devuelve_409_y_no_crea_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long v1 = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));
        corregir(v1, compra(HOY, queso, "1", "KILOGRAMO", 1_100_000)).andExpect(status().isCreated());

        corregir(v1, compra(HOY, queso, "1", "KILOGRAMO", 9_000_000)).andExpect(status().isConflict());

        mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio)).andExpect(jsonPath("$.total").value(1));
        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1100.0));
    }

    @Test
    void corregir_una_compra_inexistente_devuelve_404() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        corregir(999_999, compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isNotFound());
        assertSinCompras();
    }

    @Test
    void un_reemplazo_invalido_deja_la_original_intacta() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long original = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));

        corregir(original, compra(HOY, queso, "1", "LITRO", 1_000_000)).andExpect(status().isBadRequest());
        corregir(original, compra(HOY, queso, "0", "KILOGRAMO", 1_000_000)).andExpect(status().isBadRequest());

        mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio))
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.contenido[0].anulada").value(false));
        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0));
    }

    @Test
    void un_insumo_quitado_en_la_correccion_vuelve_a_su_costo_anterior() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long ticket = idDe(comprar("""
                {"fecha":"%s","items":[
                  {"insumoId":%d,"cantidad":1,"unidad":"KILOGRAMO","costoCentavos":1000000},
                  {"insumoId":%d,"cantidad":15,"unidad":"UNIDAD","costoCentavos":1500000}]}
                """.formatted(HOY, queso, tapas)).andExpect(status().isCreated()));

        // The tapas were not in this ticket after all.
        corregir(ticket, compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0))
                .andExpect(jsonPath("$[1].nombre").value("Tapas"))
                .andExpect(jsonPath("$[1].costoUnitario").value(nullValue()));
    }

    @Test
    void empleado_no_puede_corregir() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long id = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));

        mvc.perform(post("/api/compras/{id}/corregir", id).with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(compra(HOY, queso, "1", "KILOGRAMO", 2_000_000)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio)).andExpect(jsonPath("$.total").value(1));
    }

    // ---------- paged list and detail ----------

    @Test
    void el_listado_es_paginado_y_trae_el_resumen_sin_items() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        for (int i = 0; i < 3; i++) {
            comprar(compra(HOY.minusDays(i), queso, "1", "KILOGRAMO", 1_000_000 + i)).andExpect(status().isCreated());
        }

        mvc.perform(get("/api/compras").param("pagina", "1").param("tamanio", "2").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.tamanio").value(2))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.contenido[0].cantidadItems").value(1))
                .andExpect(jsonPath("$.contenido[0].totalCentavos").value(1_000_002))
                .andExpect(jsonPath("$.contenido[0].items").doesNotExist());
    }

    @Test
    void filtra_por_texto_desde_la_url() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());   // proveedor "Mayorista"

        mvc.perform(get("/api/compras").param("texto", "MAYOR").with(duenio)).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/compras").param("texto", "carnicería").with(duenio)).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void un_estado_inexistente_o_una_fecha_mal_escrita_dan_400() throws Exception {
        mvc.perform(get("/api/compras").param("estado", "cualquiercosa").with(duenio))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get("/api/compras").param("desde", "ayer").with(duenio))
                .andExpect(status().isBadRequest());
    }

    @Test
    void un_tamanio_de_pagina_por_encima_de_100_da_400() throws Exception {
        mvc.perform(get("/api/compras").param("tamanio", "1000000").with(duenio))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("no puede superar 100")));
    }

    @Test
    void el_detalle_trae_los_items() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long id = idDe(comprar(compra(HOY, queso, "5", "KILOGRAMO", 4_250_000)).andExpect(status().isCreated()));

        mvc.perform(get("/api/compras/{id}", id).with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].insumoNombre").value("Queso"))
                .andExpect(jsonPath("$.items[0].costoUnitario").value(850.0));
        mvc.perform(get("/api/compras/{id}", 999_999).with(duenio)).andExpect(status().isNotFound());
    }

    @Test
    void empleado_no_puede_ver_el_detalle() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long id = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));
        mvc.perform(get("/api/compras/{id}", id).with(empleado)).andExpect(status().isForbidden());
    }

    // ---------- S8: validation, nothing persisted ----------

    @Test
    void compra_sin_items_devuelve_400() throws Exception {
        comprar("{\"fecha\":\"%s\",\"items\":[]}".formatted(HOY)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void cantidad_cero_o_negativa_devuelve_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "0", "KILOGRAMO", 1_000_000)).andExpect(status().isBadRequest());
        comprar(compra(HOY, queso, "-1", "KILOGRAMO", 1_000_000)).andExpect(status().isBadRequest());
        assertSinCompras();
        insumos().andExpect(jsonPath("$[0].costoUnitario").value(nullValue()));
    }

    @Test
    void costo_cero_devuelve_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 0)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void costo_negativo_devuelve_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", -100)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void body_vacio_devuelve_400() throws Exception {
        comprar("{}").andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void cantidad_con_mas_de_4_decimales_devuelve_400() throws Exception {
        // numeric(18,4) would round 0.00001 to 0 and the DB CHECK would fail with a 500.
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "0.00001", "GRAMO", 100))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertSinCompras();
    }

    @Test
    void cantidad_que_no_entra_en_la_columna_devuelve_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "999999999999999", "GRAMO", 100)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void cantidad_que_se_desborda_al_convertir_a_unidad_base_devuelve_400() throws Exception {
        // 14 integer digits fit as input, but x1000 (kg -> g) no longer fits numeric(18,4).
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "99999999999999", "KILOGRAMO", 100)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void fecha_futura_devuelve_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY.plusDays(1), queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void insumo_inexistente_devuelve_400() throws Exception {
        comprar(compra(HOY, 999_999, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void insumo_inactivo_devuelve_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        jdbc.update("UPDATE insumo SET activo = false WHERE id = ?", queso);

        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void mismo_insumo_dos_veces_en_una_compra_devuelve_400() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar("""
                {"fecha":"%s","items":[
                  {"insumoId":%d,"cantidad":1,"unidad":"KILOGRAMO","costoCentavos":1000000},
                  {"insumoId":%d,"cantidad":500,"unidad":"GRAMO","costoCentavos":500000}]}
                """.formatted(HOY, queso, queso))
                .andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void unidad_incompatible_devuelve_400_y_no_cambia_el_costo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());

        comprar(compra(HOY, queso, "1", "LITRO", 9_000_000))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1000.0));
        mvc.perform(get("/api/compras").param("estado", "TODAS").with(duenio)).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void la_compra_registra_quien_la_cargo() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());

        Long registradaPor = jdbc.queryForObject("SELECT registrada_por FROM compra", Long.class);
        assertThat(registradaPor).isEqualTo(usuarios.findByEmail(DUENIO_EMAIL).orElseThrow().getId());
    }

    // ---------- codigo-insumos-edicion S2: the code as text ----------

    @Test
    void la_compra_expone_su_codigo_como_texto_en_el_alta_el_listado_y_el_detalle() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        ResultActions alta = comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());
        long id = idDe(alta);
        long codigo = codigoDe(alta);
        alta.andExpect(jsonPath("$.codigoVisible").value("CO-" + codigo));

        mvc.perform(get("/api/compras").with(duenio))
                .andExpect(jsonPath("$.contenido[0].codigo").value(codigo))
                .andExpect(jsonPath("$.contenido[0].codigoVisible").value("CO-" + codigo));
        mvc.perform(get("/api/compras/{id}", id).with(duenio))
                .andExpect(jsonPath("$.codigoVisible").value("CO-" + codigo));
    }

    // ---------- codigo-insumos-edicion S3: search by code ----------

    private ResultActions buscarCompras(String texto, String... estado) throws Exception {
        var request = get("/api/compras").param("texto", texto).with(duenio);
        if (estado.length > 0) {
            request.param("estado", estado[0]);
        }
        return mvc.perform(request).andExpect(status().isOk());
    }

    @Test
    void buscar_por_codigo_encuentra_esa_compra_y_no_otras() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar("""
                {"fecha":"%s","proveedor":"Diarco","items":[
                  {"insumoId":%d,"cantidad":1,"unidad":"KILOGRAMO","costoCentavos":1000000}]}
                """.formatted(HOY, queso)).andExpect(status().isCreated());
        ResultActions buscada = comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_100_000)).andExpect(status().isCreated());
        long codigo = codigoDe(buscada);
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_200_000)).andExpect(status().isCreated());

        for (String texto : new String[] {"CO-" + codigo, "co-" + codigo, " CO-" + codigo + " ", String.valueOf(codigo)}) {
            buscarCompras(texto)
                    .andExpect(jsonPath("$.total").value(1))
                    .andExpect(jsonPath("$.contenido[0].codigo").value(codigo));
        }
        // Not a code: the supplier/supply search runs as before.
        buscarCompras("Diarco").andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].proveedor").value("Diarco"));
        buscarCompras("CO-").andExpect(jsonPath("$.total").value(0));
        buscarCompras("CO-999999999").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void buscar_por_codigo_trae_la_version_actual_y_respeta_los_demas_filtros() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        ResultActions alta = comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());
        long codigo = codigoDe(alta);
        long actual = idDe(corregir(idDe(alta), compra(HOY, queso, "1", "KILOGRAMO", 1_100_000))
                .andExpect(status().isCreated()));

        buscarCompras("CO-" + codigo, "TODAS")
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(actual));
        buscarCompras("CO-" + codigo, "ANULADAS").andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/compras").param("texto", "CO-" + codigo).param("hasta", HOY.minusDays(1).toString())
                        .with(duenio))
                .andExpect(jsonPath("$.total").value(0));
    }

    // ---------- codigo-insumos-edicion S7: an edit without changes ----------

    private int filasDelCodigo(long codigo) {
        return jdbc.queryForObject("SELECT count(*) FROM compra WHERE codigo = ?", Integer.class, codigo);
    }

    private String quesoYTapas(String proveedor, long costoQueso, long queso, long tapas, boolean alReves) {
        String q = "{\"insumoId\":%d,\"cantidad\":1,\"unidad\":\"KILOGRAMO\",\"costoCentavos\":%d}".formatted(queso, costoQueso);
        String t = "{\"insumoId\":%d,\"cantidad\":15,\"unidad\":\"UNIDAD\",\"costoCentavos\":1500000}".formatted(tapas);
        return "{\"fecha\":\"%s\",\"proveedor\":\"%s\",\"items\":[%s,%s]}"
                .formatted(HOY, proveedor, alReves ? t : q, alReves ? q : t);
    }

    @Test
    void editar_sin_cambios_devuelve_la_misma_compra_y_no_crea_una_version() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        ResultActions alta = comprar(quesoYTapas("Diarco", 1_000_000, queso, tapas, false)).andExpect(status().isCreated());
        long id = idDe(alta);
        long codigo = codigoDe(alta);
        String costoAntes = insumos().andReturn().getResponse().getContentAsString();

        corregir(id, quesoYTapas("Diarco", 1_000_000, queso, tapas, false))
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.anulada").value(false))
                .andExpect(jsonPath("$.items", hasSize(2)));

        assertThat(filasDelCodigo(codigo)).isEqualTo(1);
        mvc.perform(get("/api/compras/{id}", id).with(duenio)).andExpect(jsonPath("$.anulada").value(false));
        assertThat(insumos().andReturn().getResponse().getContentAsString()).isEqualTo(costoAntes);
    }

    @Test
    void editar_con_los_items_en_otro_orden_y_el_proveedor_con_espacios_tampoco_crea_una_version() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        ResultActions alta = comprar(quesoYTapas("Diarco", 1_000_000, queso, tapas, false)).andExpect(status().isCreated());
        long id = idDe(alta);

        corregir(id, quesoYTapas("  Diarco ", 1_000_000, queso, tapas, true)).andExpect(jsonPath("$.id").value(id));

        assertThat(filasDelCodigo(codigoDe(alta))).isEqualTo(1);
    }

    @Test
    void editar_sin_cambios_no_consume_un_codigo_de_la_secuencia() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        String ticket = compra(HOY, queso, "1", "KILOGRAMO", 1_000_000);
        ResultActions alta = comprar(ticket).andExpect(status().isCreated());
        long codigo = codigoDe(alta);

        corregir(idDe(alta), ticket).andExpect(jsonPath("$.id").value(idDe(alta)));

        long siguiente = codigoDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 900_000)).andExpect(status().isCreated()));
        assertThat(siguiente).isEqualTo(codigo + 1);
    }

    @Test
    void editar_un_solo_costo_crea_una_version_nueva() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        ResultActions alta = comprar(quesoYTapas("Diarco", 1_000_000, queso, tapas, false)).andExpect(status().isCreated());
        long id = idDe(alta);

        long nueva = idDe(corregir(id, quesoYTapas("Diarco", 1_100_000, queso, tapas, false))
                .andExpect(status().isCreated()));

        assertThat(nueva).isNotEqualTo(id);
        assertThat(filasDelCodigo(codigoDe(alta))).isEqualTo(2);
        insumos().andExpect(jsonPath("$[0].costoUnitario").value(1100.0));
    }

    @Test
    void editar_sin_cambios_una_compra_ya_anulada_sigue_dando_409() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        String ticket = compra(HOY, queso, "1", "KILOGRAMO", 1_000_000);
        ResultActions alta = comprar(ticket).andExpect(status().isCreated());
        long id = idDe(alta);
        mvc.perform(post("/api/compras/{id}/anular", id).with(duenio).with(csrf()).with(nuevaClave())).andExpect(status().isNoContent());

        corregir(id, ticket).andExpect(status().isConflict());

        assertThat(filasDelCodigo(codigoDe(alta))).isEqualTo(1);
    }

    // ---------- codigo-insumos-edicion S4 / S5: editing a supply ----------

    private ResultActions editarInsumo(RequestPostProcessor quien, long id, String json) throws Exception {
        return mvc.perform(put("/api/insumos/{id}", id).with(quien).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions editarInsumo(long id, String json) throws Exception {
        return editarInsumo(duenio, id, json);
    }

    private ResultActions todosLosInsumos() throws Exception {
        return mvc.perform(get("/api/insumos").param("estado", "TODOS").with(duenio)).andExpect(status().isOk());
    }

    /** The version a client would read right now (a purchase updates the cached cost and bumps it). */
    private int versionDe(long id) throws Exception {
        String body = todosLosInsumos().andReturn().getResponse().getContentAsString();
        return JsonPath.<java.util.List<Integer>>read(body, "$[?(@.id == %d)].version".formatted(id)).getFirst();
    }

    /** Asserts the supply is exactly as it was: name, unit and version (nothing was written). */
    private void assertInsumoIntacto(long id, String nombre, String unidad, int version) throws Exception {
        todosLosInsumos()
                .andExpect(jsonPath("$[?(@.id == %d)].nombre".formatted(id)).value(contains(nombre)))
                .andExpect(jsonPath("$[?(@.id == %d)].unidadBase".formatted(id)).value(contains(unidad)))
                .andExpect(jsonPath("$[?(@.id == %d)].version".formatted(id)).value(contains(version)));
    }

    @Test
    void editar_un_insumo_anonimo_da_401_y_empleado_403_sin_cambiar_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        String json = "{\"nombre\":\"Otro\",\"version\":0}";

        mvc.perform(put("/api/insumos/{id}", queso).with(csrf()).with(nuevaClave()).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());
        editarInsumo(empleado, queso, json).andExpect(status().isForbidden());

        assertInsumoIntacto(queso, "Queso", "GRAMO", 0);
    }

    @Test
    void renombrar_un_insumo_cambia_su_nombre_tambien_en_las_compras_pasadas() throws Exception {
        long queso = crearInsumo("Queso muzzarella", "GRAMO");
        long compraId = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));
        int version = versionDe(queso);

        editarInsumo(queso, "{\"nombre\":\"  Queso muzzarella Benavidez \",\"version\":%d}".formatted(version))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(queso))
                .andExpect(jsonPath("$.nombre").value("Queso muzzarella Benavidez"))
                .andExpect(jsonPath("$.unidadBase").value("GRAMO"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.version").value(version + 1));

        insumos().andExpect(jsonPath("$[0].nombre").value("Queso muzzarella Benavidez"))
                .andExpect(jsonPath("$[0].costoUnitario").value(1000.0));
        mvc.perform(get("/api/compras/{id}", compraId).with(duenio))
                .andExpect(jsonPath("$.items[0].insumoNombre").value("Queso muzzarella Benavidez"));
    }

    @Test
    void renombrar_cambiando_solo_mayusculas_no_choca_consigo_mismo() throws Exception {
        long queso = crearInsumo("queso", "GRAMO");

        editarInsumo(queso, "{\"nombre\":\"Queso\",\"version\":0}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Queso"));
    }

    @Test
    void renombrar_con_el_nombre_de_otro_insumo_da_409_y_no_cambia_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        crearInsumo("Tapas", "UNIDAD");

        editarInsumo(queso, "{\"nombre\":\" TAPAS \",\"version\":0}")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Ya existe un insumo llamado 'TAPAS'"));

        assertInsumoIntacto(queso, "Queso", "GRAMO", 0);
    }

    @Test
    void renombrar_con_un_nombre_vacio_o_sin_version_da_400_y_no_cambia_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");

        editarInsumo(queso, "{\"nombre\":\"   \",\"version\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        editarInsumo(queso, "{\"nombre\":\"Otro\"}").andExpect(status().isBadRequest());
        editarInsumo(queso, "{\"version\":0}").andExpect(status().isBadRequest());

        assertInsumoIntacto(queso, "Queso", "GRAMO", 0);
    }

    @Test
    void editar_con_una_version_vieja_da_409_y_no_pisa_el_cambio_del_otro() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        editarInsumo(queso, "{\"nombre\":\"Queso Benavidez\",\"version\":0}").andExpect(status().isOk());

        editarInsumo(queso, "{\"nombre\":\"Queso Mimito\",\"version\":0}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Otra persona modificó estos datos al mismo tiempo. Volvé a intentarlo."));

        assertInsumoIntacto(queso, "Queso Benavidez", "GRAMO", 1);
    }

    @Test
    void editar_un_insumo_inexistente_da_404() throws Exception {
        editarInsumo(999_999, "{\"nombre\":\"Otro\",\"version\":0}")
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        todosLosInsumos().andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void sin_compras_se_puede_cambiar_la_unidad() throws Exception {
        long aceite = crearInsumo("Aceite", "GRAMO");

        editarInsumo(aceite, "{\"nombre\":\"Aceite\",\"unidadBase\":\"MILILITRO\",\"version\":0}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadBase").value("MILILITRO"));

        assertInsumoIntacto(aceite, "Aceite", "MILILITRO", 1);
        // The new unit is the one purchases must use now.
        comprar(compra(HOY, aceite, "1", "LITRO", 500_000)).andExpect(status().isCreated());
    }

    @Test
    void con_compras_aunque_esten_anuladas_no_se_puede_cambiar_la_unidad() throws Exception {
        long aceite = crearInsumo("Aceite", "GRAMO");
        long compraId = idDe(comprar(compra(HOY, aceite, "1", "KILOGRAMO", 500_000)).andExpect(status().isCreated()));
        mvc.perform(post("/api/compras/{id}/anular", compraId).with(duenio).with(csrf()).with(nuevaClave())).andExpect(status().isNoContent());
        int version = versionDe(aceite);

        editarInsumo(aceite, "{\"nombre\":\"Aceite girasol\",\"unidadBase\":\"MILILITRO\",\"version\":%d}".formatted(version))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "No se puede cambiar la unidad de un insumo que ya tiene compras. Creá un insumo nuevo y desactivá este."));

        // Rejected as a whole: the name in the same request was not applied either.
        assertInsumoIntacto(aceite, "Aceite", "GRAMO", version);
    }

    // ---------- stock L21: unidadEditable tells the form whether the unit can still change ----------

    private ResultActions unidadEditableDe(long id, boolean esperado) throws Exception {
        return todosLosInsumos()
                .andExpect(jsonPath("$[?(@.id == %d)].unidadEditable".formatted(id)).value(contains(esperado)));
    }

    @Test
    void un_insumo_nuevo_tiene_la_unidad_editable() throws Exception {
        long aceite = crearInsumo("Aceite", "GRAMO");

        unidadEditableDe(aceite, true);
        editarInsumo(aceite, "{\"nombre\":\"Aceite girasol\",\"version\":0}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadEditable").value(true));
    }

    @Test
    void con_una_compra_la_unidad_deja_de_ser_editable_en_el_listado_y_en_la_edicion() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());

        unidadEditableDe(queso, false);
        unidadEditableDe(tapas, true);
        editarInsumo(queso, "{\"nombre\":\"Queso Mimito\",\"version\":%d}".formatted(versionDe(queso)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadEditable").value(false));
    }

    @Test
    void con_una_compra_anulada_la_unidad_tampoco_es_editable() throws Exception {
        long aceite = crearInsumo("Aceite", "GRAMO");
        long compraId = idDe(comprar(compra(HOY, aceite, "1", "KILOGRAMO", 500_000)).andExpect(status().isCreated()));
        mvc.perform(post("/api/compras/{id}/anular", compraId).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());

        unidadEditableDe(aceite, false);
    }

    @Test
    void con_compras_mandar_la_misma_unidad_no_es_un_cambio() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());

        editarInsumo(queso, "{\"nombre\":\"Queso Mimito\",\"unidadBase\":\"GRAMO\",\"version\":%d}"
                .formatted(versionDe(queso)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Queso Mimito"))
                .andExpect(jsonPath("$.unidadBase").value("GRAMO"));
    }

    // ---------- codigo-insumos-edicion S6: deactivate / reactivate ----------

    private ResultActions desactivar(RequestPostProcessor quien, long id) throws Exception {
        return mvc.perform(post("/api/insumos/{id}/desactivar", id).with(quien).with(csrf()).with(nuevaClave()));
    }

    private ResultActions reactivar(RequestPostProcessor quien, long id) throws Exception {
        return mvc.perform(post("/api/insumos/{id}/reactivar", id).with(quien).with(csrf()).with(nuevaClave()));
    }

    @Test
    void desactivar_lo_saca_del_listado_por_defecto_y_lo_muestra_con_el_filtro() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");

        desactivar(duenio, queso).andExpect(status().isNoContent());

        insumos().andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(tapas))
                .andExpect(jsonPath("$[0].activo").value(true));
        mvc.perform(get("/api/insumos").param("estado", "ACTIVOS").with(duenio))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/insumos").param("estado", "INACTIVOS").with(duenio))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(queso))
                .andExpect(jsonPath("$[0].activo").value(false));
        todosLosInsumos().andExpect(jsonPath("$", hasSize(2)));

        // An inactive supply cannot be bought.
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isBadRequest());
        assertSinCompras();
    }

    @Test
    void reactivar_lo_devuelve_al_listado() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        desactivar(duenio, queso).andExpect(status().isNoContent());

        reactivar(duenio, queso).andExpect(status().isNoContent());

        insumos().andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].activo").value(true));
        comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated());
    }

    @Test
    void desactivar_uno_inactivo_o_reactivar_uno_activo_da_409_y_no_cambia_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        desactivar(duenio, tapas).andExpect(status().isNoContent());

        reactivar(duenio, queso).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("El insumo 'Queso' ya está activo"));
        desactivar(duenio, tapas).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El insumo 'Tapas' ya está inactivo"));

        mvc.perform(get("/api/insumos").param("estado", "INACTIVOS").with(duenio))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(tapas));
        insumos().andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(queso));
    }

    @Test
    void desactivar_o_reactivar_un_insumo_inexistente_da_404() throws Exception {
        desactivar(duenio, 999_999).andExpect(status().isNotFound());
        reactivar(duenio, 999_999).andExpect(status().isNotFound());
    }

    @Test
    void desactivar_y_reactivar_anonimo_da_401_y_empleado_403_sin_cambiar_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        desactivar(duenio, tapas).andExpect(status().isNoContent());

        mvc.perform(post("/api/insumos/{id}/desactivar", queso).with(csrf()).with(nuevaClave())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/insumos/{id}/reactivar", tapas).with(csrf()).with(nuevaClave())).andExpect(status().isUnauthorized());
        desactivar(empleado, queso).andExpect(status().isForbidden());
        reactivar(empleado, tapas).andExpect(status().isForbidden());

        insumos().andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(queso));
    }

    @Test
    void un_estado_de_insumo_inexistente_da_400() throws Exception {
        mvc.perform(get("/api/insumos").param("estado", "BORRADOS").with(duenio))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void el_listado_de_insumos_trae_activo_y_version() throws Exception {
        crearInsumo("Queso", "GRAMO");

        insumos().andExpect(jsonPath("$[0].activo").value(true))
                .andExpect(jsonPath("$[0].version").value(0));
    }

    // ---------- orden-columnas S2: sortable purchases list ----------

    private void comprarConProveedor(LocalDate fecha, String proveedor, long insumoId, long totalCentavos) throws Exception {
        String quien = proveedor == null ? "null" : "\"" + proveedor + "\"";
        comprar("""
                {"fecha":"%s","proveedor":%s,"items":[
                  {"insumoId":%d,"cantidad":1,"unidad":"KILOGRAMO","costoCentavos":%d}]}
                """.formatted(fecha, quien, insumoId, totalCentavos)).andExpect(status().isCreated());
    }

    /**
     * Four purchases, created in this order (so their codes ascend in this order) and told apart by total:
     * 3000 "Carnicería" HOY-2, 1000 no supplier HOY, 2000 "almacén" HOY-1, 4000 "Carnes del Sur" HOY-3.
     */
    private void cuatroComprasParaOrdenar() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprarConProveedor(HOY.minusDays(2), "Carnicería", queso, 3_000);
        comprarConProveedor(HOY, null, queso, 1_000);
        comprarConProveedor(HOY.minusDays(1), "almacén", queso, 2_000);
        comprarConProveedor(HOY.minusDays(3), "Carnes del Sur", queso, 4_000);
    }

    private ResultActions comprasOrdenadas(String orden) throws Exception {
        return mvc.perform(get("/api/compras").param("orden", orden).with(duenio)).andExpect(status().isOk());
    }

    private static org.hamcrest.Matcher<Iterable<? extends Integer>> totales(Integer... totales) {
        return contains(totales);
    }

    @Test
    void sin_orden_sigue_el_orden_de_siempre_fecha_descendente() throws Exception {
        cuatroComprasParaOrdenar();
        mvc.perform(get("/api/compras").with(duenio))
                .andExpect(jsonPath("$.contenido[*].totalCentavos", totales(1_000, 2_000, 3_000, 4_000)));
    }

    @Test
    void ordena_por_fecha_en_ambos_sentidos() throws Exception {
        cuatroComprasParaOrdenar();
        comprasOrdenadas("fecha,desc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(1_000, 2_000, 3_000, 4_000)));
        comprasOrdenadas("fecha,asc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(4_000, 3_000, 2_000, 1_000)));
    }

    @Test
    void ordena_por_codigo_en_ambos_sentidos() throws Exception {
        cuatroComprasParaOrdenar();
        comprasOrdenadas("codigo,desc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(4_000, 2_000, 1_000, 3_000)));
        comprasOrdenadas("codigo,asc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(3_000, 1_000, 2_000, 4_000)));
    }

    @Test
    void ordena_por_proveedor_sin_distinguir_mayusculas_y_las_sin_proveedor_van_al_final() throws Exception {
        cuatroComprasParaOrdenar();
        comprasOrdenadas("proveedor,asc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(2_000, 4_000, 3_000, 1_000)));
        comprasOrdenadas("proveedor,desc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(3_000, 4_000, 2_000, 1_000)));
    }

    @Test
    void ordena_por_total_en_ambos_sentidos() throws Exception {
        cuatroComprasParaOrdenar();
        comprasOrdenadas("total,desc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(4_000, 3_000, 2_000, 1_000)));
        comprasOrdenadas("total,asc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(1_000, 2_000, 3_000, 4_000)));
    }

    @Test
    void empata_por_id_con_la_misma_fecha() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        comprarConProveedor(HOY, "Uno", queso, 1_000);
        comprarConProveedor(HOY, "Dos", queso, 2_000);
        comprarConProveedor(HOY, "Tres", queso, 3_000);
        comprasOrdenadas("fecha,asc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(1_000, 2_000, 3_000)));
        comprasOrdenadas("fecha,desc").andExpect(jsonPath("$.contenido[*].totalCentavos", totales(3_000, 2_000, 1_000)));
    }

    @Test
    void el_orden_se_combina_con_los_filtros_y_la_paginacion() throws Exception {
        cuatroComprasParaOrdenar();
        mvc.perform(get("/api/compras").param("texto", "carn").param("orden", "total,asc").with(duenio))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.contenido[*].totalCentavos", totales(3_000, 4_000)));
        mvc.perform(get("/api/compras").param("texto", "carn").param("orden", "total,desc").with(duenio))
                .andExpect(jsonPath("$.contenido[*].totalCentavos", totales(4_000, 3_000)));
        mvc.perform(get("/api/compras").param("orden", "fecha,asc").param("tamanio", "2").param("pagina", "1").with(duenio))
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.contenido[*].totalCentavos", totales(2_000, 1_000)));
        mvc.perform(get("/api/compras").param("orden", "total,desc").param("tamanio", "2").param("pagina", "1").with(duenio))
                .andExpect(jsonPath("$.contenido[*].totalCentavos", totales(2_000, 1_000)));
    }

    @Test
    void un_orden_desconocido_da_400() throws Exception {
        for (String orden : new String[] {"costo,desc", "fecha,arriba", "fecha", "fecha,desc,asc", ",desc", "c.fecha,asc"}) {
            mvc.perform(get("/api/compras").param("orden", orden).with(duenio))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("orden")));
        }
    }
}
