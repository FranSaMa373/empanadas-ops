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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
        String body = mvc.perform(post("/api/insumos").with(duenio).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"%s\",\"unidadBase\":\"%s\"}".formatted(nombre, unidadBase)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions comprar(String json) throws Exception {
        return mvc.perform(post("/api/compras").with(duenio).with(csrf())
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
        mvc.perform(post("/api/insumos").with(empleado).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Queso\",\"unidadBase\":\"GRAMO\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void empleado_no_puede_registrar_ni_anular_compras() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long id = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));

        mvc.perform(post("/api/compras").with(empleado).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(compra(HOY, queso, "1", "KILOGRAMO", 2_000_000)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/compras/{id}/anular", id).with(empleado).with(csrf()))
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

        mvc.perform(post("/api/insumos").with(duenio).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"QUESO\",\"unidadBase\":\"GRAMO\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        insumos().andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void nombre_vacio_devuelve_400() throws Exception {
        mvc.perform(post("/api/insumos").with(duenio).with(csrf())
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

        mvc.perform(post("/api/compras/{id}/anular", nueva).with(duenio).with(csrf()))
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

        mvc.perform(post("/api/compras/{id}/anular", unica).with(duenio).with(csrf()))
                .andExpect(status().isNoContent());

        insumos().andExpect(jsonPath("$[0].costoUnitario").value(nullValue()))
                .andExpect(jsonPath("$[0].costoActualizadoEn").value(nullValue()));
    }

    @Test
    void anular_dos_veces_devuelve_409() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long id = idDe(comprar(compra(HOY, queso, "1", "KILOGRAMO", 1_000_000)).andExpect(status().isCreated()));
        mvc.perform(post("/api/compras/{id}/anular", id).with(duenio).with(csrf())).andExpect(status().isNoContent());

        mvc.perform(post("/api/compras/{id}/anular", id).with(duenio).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void anular_una_compra_inexistente_devuelve_404() throws Exception {
        mvc.perform(post("/api/compras/{id}/anular", 999_999).with(duenio).with(csrf()))
                .andExpect(status().isNotFound());
    }

    // ---------- S12: correcting a purchase ----------

    private ResultActions corregir(long id, String json) throws Exception {
        return mvc.perform(post("/api/compras/{id}/corregir", id).with(duenio).with(csrf())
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

        mvc.perform(post("/api/compras/{id}/corregir", id).with(empleado).with(csrf())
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
}
