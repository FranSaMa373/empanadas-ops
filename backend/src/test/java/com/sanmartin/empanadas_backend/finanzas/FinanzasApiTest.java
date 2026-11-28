package com.sanmartin.empanadas_backend.finanzas;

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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FinanzasApiTest {

    private static final String DUENIO_EMAIL = "duenio@finanzas.test";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));
    private static final String COSTOS = "/api/finanzas/costos-fijos";

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;

    private final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    private final RequestPostProcessor empleado = user("empleado@finanzas.test").roles("EMPLEADO");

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
        jdbc.update("DELETE FROM costo_fijo_monto");
        jdbc.update("DELETE FROM costo_fijo");
        // the week V20 seeds: every day 19:00–23:00 (the order tests rely on it too)
        jdbc.update("DELETE FROM jornada_intervalo");
        jdbc.update("INSERT INTO jornada_intervalo (dia, desde, hasta) SELECT d, '19:00', '23:00' FROM generate_series(1, 7) d");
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
        usuarios.findByEmail(DUENIO_EMAIL).ifPresent(usuarios::delete);
    }

    // ---------- helpers ----------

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

    private static long leer(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    private ResultActions enviar(String metodo, String url, String json, Object... vars) throws Exception {
        var builder = switch (metodo) {
            case "POST" -> post(url, vars);
            case "PUT" -> put(url, vars);
            default -> throw new IllegalArgumentException(metodo);
        };
        return mvc.perform(builder.with(duenio).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions consultar(String url, Object... vars) throws Exception {
        return mvc.perform(get(url, vars).with(duenio));
    }

    private ResultActions crearCosto(String concepto, String categoria, String frecuencia, long monto, LocalDate desde)
            throws Exception {
        String fecha = desde == null ? "null" : "\"%s\"".formatted(desde);
        return enviar("POST", COSTOS, """
                {"concepto":"%s","categoria":"%s","frecuencia":"%s","monto":%d,"vigenteDesde":%s}
                """.formatted(concepto, categoria, frecuencia, monto, fecha));
    }

    private long costo(String concepto, String categoria, String frecuencia, long monto) throws Exception {
        return leer(crearCosto(concepto, categoria, frecuencia, monto, null).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions agregarMonto(long id, long monto, LocalDate desde) throws Exception {
        String fecha = desde == null ? "null" : "\"%s\"".formatted(desde);
        return enviar("POST", COSTOS + "/{id}/montos", "{\"monto\":%d,\"vigenteDesde\":%s}".formatted(monto, fecha), id);
    }

    /** S15: the shop opens the first {@code dias} weekdays (19:00–23:00) and closes the rest, through pedidos' API. */
    private void abrirDias(int dias) throws Exception {
        String[] nombres = {"LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO"};
        StringBuilder json = new StringBuilder("{\"dias\":[");
        for (int i = 0; i < nombres.length; i++) {
            String intervalos = i < dias ? "{\"desde\":\"19:00\",\"hasta\":\"23:00\"}" : "";
            json.append(i == 0 ? "" : ",").append("{\"dia\":\"%s\",\"intervalos\":[%s]}".formatted(nombres[i], intervalos));
        }
        enviar("PUT", "/api/pedidos/configuracion", json.append("]}").toString()).andExpect(status().isOk());
    }

    // catalog data, as CatalogoApiTest builds it

    private void preciarComun(long precio) throws Exception {
        long id = leer(consultar("/api/catalogo/tarifas"), "$[0].id");
        long version = leer(consultar("/api/catalogo/tarifas"), "$[0].version");
        enviar("PUT", "/api/catalogo/tarifas/{id}",
                "{\"nombre\":\"Común\",\"precioUnidad\":%d,\"version\":%d}".formatted(precio, version), id)
                .andExpect(status().isOk());
    }

    private long crearProducto(String nombre) throws Exception {
        return leer(enviar("POST", "/api/productos", "{\"nombre\":\"%s\"}".formatted(nombre))
                .andExpect(status().isCreated()), "$.id");
    }

    private long crearInsumo(String nombre, String unidadBase) throws Exception {
        return leer(enviar("POST", "/api/insumos", "{\"nombre\":\"%s\",\"unidadBase\":\"%s\"}".formatted(nombre, unidadBase))
                .andExpect(status().isCreated()), "$.id");
    }

    private void comprar(long insumoId, String cantidad, String unidad, long costoCentavos) throws Exception {
        enviar("POST", "/api/compras", """
                {"fecha":"%s","proveedor":"Mayorista","items":[
                  {"insumoId":%d,"cantidad":%s,"unidad":"%s","costoCentavos":%d}]}
                """.formatted(HOY, insumoId, cantidad, unidad, costoCentavos)).andExpect(status().isCreated());
    }

    /** A product whose recipe is 1 tapa ($2) + {@code gramosQueso} of cheese ($0,10/g), rinde 1. */
    private long productoConCosto(String nombre, long tapa, long queso, int gramosQueso) throws Exception {
        long id = crearProducto(nombre);
        long version = leer(consultar("/api/productos/{id}", id), "$.version");
        enviar("PUT", "/api/productos/{id}/receta", """
                {"rinde":1,"version":%d,"ingredientes":[{"insumoId":%d,"cantidad":1},{"insumoId":%d,"cantidad":%d}]}
                """.formatted(version, tapa, queso, gramosQueso), id).andExpect(status().isOk());
        return id;
    }

    private long tarifa(String nombre, long precio) throws Exception {
        return leer(enviar("POST", "/api/catalogo/tarifas", "{\"nombre\":\"%s\",\"precioUnidad\":%d}"
                .formatted(nombre, precio)).andExpect(status().isCreated()), "$.id");
    }

    private void asignar(long productoId, long tarifaId) throws Exception {
        enviar("PUT", "/api/catalogo/productos/{id}/tarifa", "{\"tarifaId\":%d}".formatted(tarifaId), productoId)
                .andExpect(status().isOk());
    }

    // ---------- security ----------

    @Test
    void anonimo_recibe_401_y_empleado_403() throws Exception {
        mvc.perform(get(COSTOS)).andExpect(status().isUnauthorized());
        mvc.perform(get(COSTOS).with(empleado)).andExpect(status().isForbidden());
        mvc.perform(get("/api/finanzas/equilibrio").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(post(COSTOS).with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"concepto\":\"Luz\",\"categoria\":\"SERVICIOS\",\"frecuencia\":\"BIMESTRAL\",\"monto\":1}"))
                .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM costo_fijo", Long.class)).isZero();
    }

    // ---------- fixed costs (S1, S2) ----------

    @Test
    void cada_costo_con_su_frecuencia_se_pasa_a_semana_y_mes_y_se_totaliza() throws Exception {
        crearCosto("  Alquiler ", "ALQUILER", "MENSUAL", 52_000_000L, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.concepto").value("Alquiler"))
                .andExpect(jsonPath("$.montoActual").value(52_000_000L))
                .andExpect(jsonPath("$.vigenteDesde").value(HOY.toString()))
                .andExpect(jsonPath("$.semanal").value(12_000_000L))
                .andExpect(jsonPath("$.mensual").value(52_000_000L))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.historial", hasSize(1)));
        costo("Sueldo Ana", "SUELDOS", "QUINCENAL", 26_000_000L);   // 624.000.000 a year
        costo("Luz", "SERVICIOS", "BIMESTRAL", 10_000_000L);        // 60.000.000 a year
        costo("Gas", "SERVICIOS", "BIMESTRAL", 3_000_000L);         // 18.000.000 a year

        consultar(COSTOS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].concepto", contains("Alquiler", "Gas", "Luz", "Sueldo Ana")))
                .andExpect(jsonPath("$[1].categoria").value("SERVICIOS"))
                .andExpect(jsonPath("$[1].frecuencia").value("BIMESTRAL"))
                .andExpect(jsonPath("$[1].semanal").value(346_154L))      // 18.000.000 / 52 = 346.153,85
                .andExpect(jsonPath("$[1].mensual").value(1_500_000L))
                .andExpect(jsonPath("$[2].semanal").value(1_153_846L))    // 60.000.000 / 52 = 1.153.846,15
                .andExpect(jsonPath("$[3].semanal").value(12_000_000L))
                .andExpect(jsonPath("$[3].mensual").value(52_000_000L));

        consultar("/api/finanzas/resumen")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(4))
                .andExpect(jsonPath("$.semanal").value(25_500_000L))      // 1.326.000.000 / 52
                .andExpect(jsonPath("$.mensual").value(110_500_000L))     // 1.326.000.000 / 12
                .andExpect(jsonPath("$.porCategoria[*].categoria", contains("SERVICIOS", "ALQUILER", "SUELDOS")))
                .andExpect(jsonPath("$.porCategoria[0].cantidad").value(2))
                .andExpect(jsonPath("$.porCategoria[0].semanal").value(1_500_000L))
                .andExpect(jsonPath("$.porCategoria[0].mensual").value(6_500_000L))
                .andExpect(jsonPath("$.porCategoria[2].semanal").value(12_000_000L));
    }

    @Test
    void crear_valida_concepto_unico_monto_y_fecha() throws Exception {
        costo("Luz", "SERVICIOS", "BIMESTRAL", 10_000_000L);

        crearCosto("LUZ", "SERVICIOS", "MENSUAL", 1L, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un costo fijo llamado 'LUZ'"));
        crearCosto("Gas", "SERVICIOS", "MENSUAL", 0L, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El monto tiene que ser mayor a 0"));
        crearCosto("Gas", "SERVICIOS", "MENSUAL", 1L, HOY.plusDays(1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La fecha del monto no puede ser futura"));
        crearCosto("Gas", "SERVICIOS", "DIARIA", 1L, null).andExpect(status().isBadRequest());
        crearCosto("Gas", "COMIDA", "MENSUAL", 1L, null).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM costo_fijo", Long.class)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM costo_fijo_monto", Long.class)).isEqualTo(1L);
    }

    @Test
    void renombrar_a_un_concepto_existente_es_409_y_con_version_vieja_tambien() throws Exception {
        costo("Luz", "SERVICIOS", "BIMESTRAL", 10_000_000L);
        long gas = costo("Gas", "SERVICIOS", "BIMESTRAL", 3_000_000L);

        enviar("PUT", COSTOS + "/{id}", "{\"concepto\":\"LUZ\",\"categoria\":\"SERVICIOS\",\"frecuencia\":\"BIMESTRAL\",\"version\":0}", gas)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un costo fijo llamado 'LUZ'"));
        enviar("PUT", COSTOS + "/{id}", "{\"concepto\":\"Gas natural\",\"categoria\":\"SERVICIOS\",\"frecuencia\":\"MENSUAL\",\"version\":3}", gas)
                .andExpect(status().isConflict());

        enviar("PUT", COSTOS + "/{id}", "{\"concepto\":\"Gas natural\",\"categoria\":\"OTROS\",\"frecuencia\":\"MENSUAL\",\"version\":0}", gas)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.concepto").value("Gas natural"))
                .andExpect(jsonPath("$.categoria").value("OTROS"))
                .andExpect(jsonPath("$.frecuencia").value("MENSUAL"))
                .andExpect(jsonPath("$.montoActual").value(3_000_000L))
                .andExpect(jsonPath("$.mensual").value(3_000_000L))
                .andExpect(jsonPath("$.version").value(1));

        consultar(COSTOS).andExpect(jsonPath("$[*].concepto", contains("Gas natural", "Luz")));
        consultar(COSTOS + "/{id}", 999_999).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe el costo fijo 999999"));
    }

    // ---------- amount history (S3) ----------

    @Test
    void cambiar_el_monto_agrega_historial_y_el_actual_es_el_ultimo_hasta_hoy() throws Exception {
        long alquiler = leer(crearCosto("Alquiler", "ALQUILER", "MENSUAL", 40_000_000L, HOY.minusDays(60))
                .andExpect(status().isCreated()), "$.id");

        agregarMonto(alquiler, 52_000_000L, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.montoActual").value(52_000_000L))
                .andExpect(jsonPath("$.vigenteDesde").value(HOY.toString()));
        // A late correction dated before the current amount goes into the history, not on top.
        agregarMonto(alquiler, 45_000_000L, HOY.minusDays(30)).andExpect(status().isCreated());

        agregarMonto(alquiler, 1L, HOY).andExpect(status().isConflict());
        agregarMonto(alquiler, 1L, HOY.plusDays(1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La fecha del monto no puede ser futura"));
        agregarMonto(alquiler, 0L, HOY.minusDays(1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El monto tiene que ser mayor a 0"));
        agregarMonto(999_999, 1L, null).andExpect(status().isNotFound());

        consultar(COSTOS + "/{id}", alquiler)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.montoActual").value(52_000_000L))
                .andExpect(jsonPath("$.semanal").value(12_000_000L))
                .andExpect(jsonPath("$.historial[*].monto", contains(52_000_000, 45_000_000, 40_000_000)))
                .andExpect(jsonPath("$.historial[*].vigenteDesde",
                        contains(HOY.toString(), HOY.minusDays(30).toString(), HOY.minusDays(60).toString())));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM costo_fijo_monto", Long.class)).isEqualTo(3L);
        consultar("/api/finanzas/resumen").andExpect(jsonPath("$.mensual").value(52_000_000L));
    }

    @Test
    void un_costo_inactivo_no_cuenta_en_los_totales() throws Exception {
        long alquiler = costo("Alquiler", "ALQUILER", "MENSUAL", 52_000_000L);
        costo("Sueldo Ana", "SUELDOS", "SEMANAL", 30_000_000L);

        enviar("POST", COSTOS + "/{id}/desactivar", "", alquiler).andExpect(status().isNoContent());
        enviar("POST", COSTOS + "/{id}/desactivar", "", alquiler).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El costo fijo 'Alquiler' ya está inactivo"));

        consultar("/api/finanzas/resumen")
                .andExpect(jsonPath("$.cantidad").value(1))
                .andExpect(jsonPath("$.semanal").value(30_000_000L))
                .andExpect(jsonPath("$.porCategoria[*].categoria", contains("SUELDOS")));
        consultar(COSTOS).andExpect(jsonPath("$[*].concepto", contains("Sueldo Ana")));
        consultar(COSTOS + "?estado=INACTIVOS").andExpect(jsonPath("$[*].concepto", contains("Alquiler")))
                .andExpect(jsonPath("$[0].activo").value(false));
        consultar(COSTOS + "?estado=TODOS").andExpect(jsonPath("$[*].concepto", contains("Alquiler", "Sueldo Ana")));

        enviar("POST", COSTOS + "/{id}/reactivar", "", alquiler).andExpect(status().isNoContent());
        consultar("/api/finanzas/resumen").andExpect(jsonPath("$.semanal").value(42_000_000L));
    }

    @Test
    void sin_costos_los_totales_son_cero() throws Exception {
        consultar("/api/finanzas/resumen")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(0))
                .andExpect(jsonPath("$.semanal").value(0))
                .andExpect(jsonPath("$.mensual").value(0))
                .andExpect(jsonPath("$.porCategoria", empty()));
        consultar(COSTOS).andExpect(jsonPath("$", empty()));
    }

    // ---------- days open: derived from the week's opening hours (pedidos S15) ----------

    @Test
    void los_dias_que_abre_salen_de_la_jornada_y_ya_no_se_editan_aca() throws Exception {
        costo("Alquiler", "ALQUILER", "SEMANAL", 1_200_000L);
        consultar("/api/finanzas/equilibrio").andExpect(status().isOk())
                .andExpect(jsonPath("$.diasAbiertos").value(7));

        abrirDias(3);
        consultar("/api/finanzas/equilibrio").andExpect(jsonPath("$.diasAbiertos").value(3));

        abrirDias(0);
        consultar("/api/finanzas/equilibrio").andExpect(status().isOk())
                .andExpect(jsonPath("$.diasAbiertos").value(0));

        consultar("/api/finanzas/configuracion").andExpect(status().isNotFound());
        enviar("PUT", "/api/finanzas/configuracion", "{\"diasAbiertos\":5}").andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM configuracion WHERE clave = 'finanzas.dias_abiertos'",
                Long.class)).isZero();
    }

    // ---------- break-even (S4, S5, S6) ----------

    @Test
    void equilibrio_en_docenas_por_semana_y_por_dia_del_que_mas_deja_al_que_menos() throws Exception {
        preciarComun(150_000L);                                       // $1.500 la común
        long lomo = tarifa("Lomo", 200_000L);
        long tapa = crearInsumo("Tapa", "UNIDAD");
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(tapa, "12", "UNIDAD", 2_400);                         // 200 c/u
        comprar(queso, "1", "KILOGRAMO", 10_000);                     // 10 c/g
        productoConCosto("Carne", tapa, queso, 100);                  // cost 1.200 → margin 148.800
        asignar(productoConCosto("Lomo", tapa, queso, 150), lomo);    // cost 1.700 → margin 198.300
        crearProducto("Humita");                                      // no recipe → left out
        costo("Alquiler", "ALQUILER", "MENSUAL", 52_000_000L);        // 12.000.000 a week
        costo("Sueldo Ana", "SUELDOS", "SEMANAL", 30_000_000L);
        abrirDias(6);

        consultar("/api/finanzas/equilibrio")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanalFijos").value(42_000_000L))
                .andExpect(jsonPath("$.diasAbiertos").value(6))
                .andExpect(jsonPath("$.minimo.producto").value("Lomo"))
                .andExpect(jsonPath("$.minimo.margenUnidad").value(198_300L))
                .andExpect(jsonPath("$.minimo.empanadasSemana").value(212))   // 211,8 rounded up
                .andExpect(jsonPath("$.minimo.docenasSemana").value(17.7))
                .andExpect(jsonPath("$.minimo.docenasDia").value(2.9))
                .andExpect(jsonPath("$.maximo.producto").value("Carne"))
                .andExpect(jsonPath("$.maximo.empanadasSemana").value(283))   // 282,3 rounded up
                .andExpect(jsonPath("$.maximo.docenasSemana").value(23.6))
                .andExpect(jsonPath("$.maximo.docenasDia").value(3.9))
                .andExpect(jsonPath("$.sinMargen", contains("Humita")))
                .andExpect(jsonPath("$.noCubren", empty()));

        abrirDias(5);
        long promo = tarifa("Promo", 1_000L);
        asignar(productoConCosto("Mini", tapa, queso, 100), promo);   // cost 1.200 > price 1.000

        consultar("/api/finanzas/equilibrio")
                .andExpect(jsonPath("$.diasAbiertos").value(5))
                .andExpect(jsonPath("$.minimo.producto").value("Lomo"))
                .andExpect(jsonPath("$.minimo.docenasDia").value(3.5))         // 212 / 60
                .andExpect(jsonPath("$.maximo").value(nullValue()))
                .andExpect(jsonPath("$.noCubren", contains("Mini")));

        // closed every day (S15): the week still needs its dozens, there is no per-day figure
        abrirDias(0);
        consultar("/api/finanzas/equilibrio")
                .andExpect(jsonPath("$.diasAbiertos").value(0))
                .andExpect(jsonPath("$.minimo.docenasSemana").value(17.7))
                .andExpect(jsonPath("$.minimo.docenasDia").value(nullValue()));
    }

    @Test
    void equilibrio_sin_productos_con_margen_no_tiene_rango() throws Exception {
        crearProducto("Humita");
        costo("Alquiler", "ALQUILER", "MENSUAL", 52_000_000L);

        consultar("/api/finanzas/equilibrio")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanalFijos").value(12_000_000L))
                .andExpect(jsonPath("$.minimo").value(nullValue()))
                .andExpect(jsonPath("$.maximo").value(nullValue()))
                .andExpect(jsonPath("$.sinMargen", contains("Humita")));
    }
}
