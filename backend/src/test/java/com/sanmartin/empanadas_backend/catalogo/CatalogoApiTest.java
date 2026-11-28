package com.sanmartin.empanadas_backend.catalogo;

import com.jayway.jsonpath.JsonPath;
import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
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
class CatalogoApiTest {

    private static final String DUENIO_EMAIL = "duenio@catalogo.test";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    // $1.500 la común, $2.000 la de lomo, en centavos.
    private static final long COMUN = 150_000L, LOMO = 200_000L;

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired PreciosPedidos preciosPedidos;

    private final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    private final RequestPostProcessor empleado = user("empleado@catalogo.test").roles("EMPLEADO");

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

    /** Back to the state V14 leaves: only Común, without price. */
    @AfterEach
    void limpiar() {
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

    private long comunId() throws Exception {
        return leer(mvc.perform(get("/api/catalogo/tarifas").with(duenio)), "$[0].id");
    }

    private void preciarComun(long precio) throws Exception {
        long id = comunId();
        long version = leer(mvc.perform(get("/api/catalogo/tarifas").with(duenio)), "$[0].version");
        enviar("PUT", "/api/catalogo/tarifas/{id}",
                "{\"nombre\":\"Común\",\"precioUnidad\":%d,\"version\":%d}".formatted(precio, version), id)
                .andExpect(status().isOk());
    }

    private ResultActions crearTarifa(String nombre, Long precio) throws Exception {
        return enviar("POST", "/api/catalogo/tarifas", "{\"nombre\":\"%s\",\"precioUnidad\":%s}".formatted(nombre, precio));
    }

    private long lomo() throws Exception {
        return leer(crearTarifa("Lomo", LOMO).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions asignar(long productoId, long tarifaId) throws Exception {
        return enviar("PUT", "/api/catalogo/productos/{id}/tarifa", "{\"tarifaId\":%d}".formatted(tarifaId), productoId);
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
        long version = leer(mvc.perform(get("/api/productos/{id}", id).with(duenio)), "$.version");
        enviar("PUT", "/api/productos/{id}/receta", """
                {"rinde":1,"version":%d,"ingredientes":[{"insumoId":%d,"cantidad":1},{"insumoId":%d,"cantidad":%d}]}
                """.formatted(version, tapa, queso, gramosQueso), id).andExpect(status().isOk());
        return id;
    }

    private long[] insumosConCosto() throws Exception {
        long tapa = crearInsumo("Tapa", "UNIDAD");
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(tapa, "12", "UNIDAD", 2_400);      // 200 c/u
        comprar(queso, "1", "KILOGRAMO", 10_000);  // 10 c/g
        return new long[]{tapa, queso};
    }

    private ResultActions crearCombo(String nombre, int cantidad, long precio, long... tarifas) throws Exception {
        return enviar("POST", "/api/catalogo/combos", "{\"nombre\":\"%s\",\"cantidad\":%d,\"precio\":%d,\"tarifaIds\":%s}"
                .formatted(nombre, cantidad, precio, java.util.Arrays.toString(tarifas)));
    }

    /** @param dias JSON array of weekdays, e.g. {@code ["TUESDAY"]} */
    private ResultActions crearComboDeDias(String nombre, int cantidad, long precio, String dias, long... tarifas)
            throws Exception {
        return enviar("POST", "/api/catalogo/combos",
                "{\"nombre\":\"%s\",\"cantidad\":%d,\"precio\":%d,\"tarifaIds\":%s,\"dias\":%s}"
                        .formatted(nombre, cantidad, precio, java.util.Arrays.toString(tarifas), dias));
    }

    private ResultActions cotizar(Long comboId, String lineas) throws Exception {
        return mvc.perform(post("/api/catalogo/cotizacion").with(duenio).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comboId\":%s,\"lineas\":[%s]}".formatted(comboId, lineas)));
    }

    /** @param dia JSON value: {@code "TUESDAY"} or {@code null} (today's business day) */
    private ResultActions cotizarEl(String dia, String lineas) throws Exception {
        return mvc.perform(post("/api/catalogo/cotizacion").with(duenio).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dia\":%s,\"lineas\":[%s]}".formatted(dia, lineas)));
    }

    private static String linea(long productoId, int cantidad) {
        return "{\"productoId\":%d,\"cantidad\":%d}".formatted(productoId, cantidad);
    }

    // ---------- security ----------

    @Test
    void anonimo_recibe_401_y_empleado_403() throws Exception {
        mvc.perform(get("/api/catalogo/tarifas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/catalogo/tarifas").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(post("/api/catalogo/tarifas").with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Lomo\",\"precioUnidad\":1}"))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM tarifa", Long.class)).isEqualTo(1L);
    }

    // ---------- tarifas (S1, S3) ----------

    @Test
    void comun_existe_sin_precio_y_al_ponerle_precio_calcula_docena_y_media() throws Exception {
        mvc.perform(get("/api/catalogo/tarifas").with(duenio))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nombre").value("Común"))
                .andExpect(jsonPath("$[0].comun").value(true))
                .andExpect(jsonPath("$[0].precioUnidad").value(nullValue()))
                .andExpect(jsonPath("$[0].precioDocena").value(nullValue()));

        preciarComun(COMUN);

        mvc.perform(get("/api/catalogo/tarifas").with(duenio))
                .andExpect(jsonPath("$[0].precioUnidad").value(COMUN))
                .andExpect(jsonPath("$[0].precioMediaDocena").value(6 * COMUN))
                .andExpect(jsonPath("$[0].precioDocena").value(12 * COMUN))
                .andExpect(jsonPath("$[0].version").value(1));
    }

    @Test
    void comun_no_se_renombra_ni_se_desactiva() throws Exception {
        long id = comunId();
        enviar("PUT", "/api/catalogo/tarifas/{id}", "{\"nombre\":\"General\",\"precioUnidad\":100,\"version\":0}", id)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La tarifa 'Común' no se puede renombrar"));
        enviar("POST", "/api/catalogo/tarifas/{id}/desactivar", "", id)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La tarifa 'Común' no se puede desactivar"));

        mvc.perform(get("/api/catalogo/tarifas").with(duenio))
                .andExpect(jsonPath("$[0].nombre").value("Común"))
                .andExpect(jsonPath("$[0].activo").value(true))
                .andExpect(jsonPath("$[0].precioUnidad").value(nullValue()));
    }

    @Test
    void crear_tarifa_valida_nombre_unico_y_precio() throws Exception {
        crearTarifa("  Lomo ", LOMO).andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Lomo"))
                .andExpect(jsonPath("$.comun").value(false))
                .andExpect(jsonPath("$.precioDocena").value(12 * LOMO));

        crearTarifa("LOMO", 1L).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe una tarifa llamada 'LOMO'"));
        crearTarifa("Especial", 0L).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El precio por unidad tiene que ser mayor a 0"));
        crearTarifa("Especial", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El precio por unidad es obligatorio"));

        mvc.perform(get("/api/catalogo/tarifas").with(duenio))
                .andExpect(jsonPath("$[*].nombre", contains("Común", "Lomo")));
    }

    @Test
    void editar_con_version_vieja_es_409_y_no_cambia_nada() throws Exception {
        long lomo = lomo();
        enviar("PUT", "/api/catalogo/tarifas/{id}", "{\"nombre\":\"Lomo\",\"precioUnidad\":1,\"version\":7}", lomo)
                .andExpect(status().isConflict());

        mvc.perform(get("/api/catalogo/tarifas").with(duenio)).andExpect(jsonPath("$[1].precioUnidad").value(LOMO));
    }

    // ---------- tarifa of a product (S2) ----------

    @Test
    void un_producto_nuevo_usa_comun_y_se_le_puede_asignar_otra_y_volver() throws Exception {
        long carne = crearProducto("Carne");
        long lomo = lomo();

        mvc.perform(get("/api/catalogo/productos/{id}/tarifa", carne).with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tarifaId").value(comunId()))
                .andExpect(jsonPath("$.tarifaNombre").value("Común"));

        asignar(carne, lomo).andExpect(status().isOk()).andExpect(jsonPath("$.tarifaNombre").value("Lomo"));
        mvc.perform(get("/api/catalogo/productos/{id}/tarifa", carne).with(duenio))
                .andExpect(jsonPath("$.tarifaNombre").value("Lomo"));

        asignar(carne, comunId()).andExpect(status().isOk()).andExpect(jsonPath("$.tarifaNombre").value("Común"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_tarifa", Long.class)).isZero();
    }

    @Test
    void asignar_valida_producto_y_tarifa() throws Exception {
        long carne = crearProducto("Carne");
        long lomo = lomo();

        asignar(999_999, lomo).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe el producto 999999"));
        asignar(carne, 999_999).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No existe la tarifa 999999"));

        enviar("POST", "/api/catalogo/tarifas/{id}/desactivar", "", lomo).andExpect(status().isNoContent());
        asignar(carne, lomo).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La tarifa 'Lomo' está inactiva"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM producto_tarifa", Long.class)).isZero();
    }

    @Test
    void una_tarifa_en_uso_no_se_desactiva() throws Exception {
        long carne = crearProducto("Lomo");
        long lomo = lomo();
        asignar(carne, lomo).andExpect(status().isOk());

        enviar("POST", "/api/catalogo/tarifas/{id}/desactivar", "", lomo)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("La tarifa 'Lomo' la usa 1 producto: pasalos a otra tarifa antes de desactivarla"));

        asignar(carne, comunId()).andExpect(status().isOk());
        crearCombo("Con lomo", 12, 1_000_000, comunId(), lomo).andExpect(status().isCreated());
        enviar("POST", "/api/catalogo/tarifas/{id}/desactivar", "", lomo)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail")
                        .value("La tarifa 'Lomo' está en 1 combo activo: sacala de ahí antes de desactivarla"));

        mvc.perform(get("/api/catalogo/tarifas").with(duenio)).andExpect(jsonPath("$[1].activo").value(true));
    }

    // ---------- combos (S5) ----------

    @Test
    void crear_editar_y_desactivar_un_combo() throws Exception {
        long lomo = lomo();
        long id = leer(crearCombo("2,5 docenas con lomo", 30, 4_000_000, lomo, comunId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(30))
                .andExpect(jsonPath("$.precio").value(4_000_000))
                .andExpect(jsonPath("$.tarifas[*].nombre", contains("Común", "Lomo"))), "$.id");

        enviar("PUT", "/api/catalogo/combos/{id}",
                "{\"nombre\":\"2,5 docenas sin lomo\",\"cantidad\":30,\"precio\":3500000,\"tarifaIds\":[%d],\"version\":0}"
                        .formatted(comunId()), id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("2,5 docenas sin lomo"))
                .andExpect(jsonPath("$.tarifas[*].nombre", contains("Común")))
                .andExpect(jsonPath("$.version").value(1));

        enviar("POST", "/api/catalogo/combos/{id}/desactivar", "", id).andExpect(status().isNoContent());
        mvc.perform(get("/api/catalogo/combos").with(duenio))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].activo").value(false));
    }

    @Test
    void un_combo_necesita_cantidad_precio_y_tarifas_activas() throws Exception {
        long lomo = lomo();
        crearCombo("Vacío", 30, 1_000, new long[0]).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El combo tiene que admitir al menos una tarifa"));
        crearCombo("Cero", 0, 1_000, lomo).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La cantidad de empanadas tiene que ser mayor a 0"));
        crearCombo("Gratis", 12, 0, lomo).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El precio tiene que ser mayor a 0"));
        crearCombo("Fantasma", 12, 1_000, 999_999).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No existe la tarifa 999999"));
        enviar("POST", "/api/catalogo/tarifas/{id}/desactivar", "", lomo).andExpect(status().isNoContent());
        crearCombo("Inactiva", 12, 1_000, lomo).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La tarifa 'Lomo' está inactiva"));
        crearCombo("Docena", 12, 1_000, comunId()).andExpect(status().isCreated());
        crearCombo("DOCENA", 12, 1_000, comunId()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un combo llamado 'DOCENA'"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM combo", Long.class)).isEqualTo(1L);
    }

    // ---------- combos by weekday (ajustes S12) ----------

    @Test
    void un_combo_se_marca_para_algunos_dias_y_sin_dias_vale_todos() throws Exception {
        long id = leer(crearComboDeDias("Martes y miércoles", 12, 1_600_000, "[\"WEDNESDAY\",\"TUESDAY\"]", comunId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dias", contains("TUESDAY", "WEDNESDAY"))), "$.id");
        crearCombo("Siempre", 12, 1_700_000, comunId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dias", hasSize(0)));

        mvc.perform(get("/api/catalogo/combos").with(duenio))
                .andExpect(jsonPath("$[0].nombre").value("Martes y miércoles"))
                .andExpect(jsonPath("$[0].dias", contains("TUESDAY", "WEDNESDAY")))
                .andExpect(jsonPath("$[1].dias", hasSize(0)));

        enviar("PUT", "/api/catalogo/combos/{id}",
                "{\"nombre\":\"Martes y miércoles\",\"cantidad\":12,\"precio\":1600000,\"tarifaIds\":[%d],\"dias\":[\"FRIDAY\"],\"version\":0}"
                        .formatted(comunId()), id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias", contains("FRIDAY")))
                .andExpect(jsonPath("$.version").value(1));
        enviar("PUT", "/api/catalogo/combos/{id}",
                "{\"nombre\":\"Martes y miércoles\",\"cantidad\":12,\"precio\":1600000,\"tarifaIds\":[%d],\"dias\":[],\"version\":1}"
                        .formatted(comunId()), id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dias", hasSize(0)));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM combo_dia", Long.class)).isZero();
    }

    @Test
    void un_dia_invalido_o_repetido_es_400_y_no_guarda_nada() throws Exception {
        crearComboDeDias("Raro", 12, 1_600_000, "[\"FUNDAY\"]", comunId()).andExpect(status().isBadRequest());
        crearComboDeDias("Doble", 12, 1_600_000, "[\"MONDAY\",\"MONDAY\"]", comunId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El lunes está repetido"));
        crearComboDeDias("Nulo", 12, 1_600_000, "[null]", comunId()).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM combo", Long.class)).isZero();

        long id = leer(crearComboDeDias("Lunes", 12, 1_600_000, "[\"MONDAY\"]", comunId()), "$.id");
        enviar("PUT", "/api/catalogo/combos/{id}",
                "{\"nombre\":\"Lunes\",\"cantidad\":12,\"precio\":1600000,\"tarifaIds\":[%d],\"dias\":[\"MONDAY\",\"MONDAY\"],\"version\":0}"
                        .formatted(comunId()), id)
                .andExpect(status().isBadRequest());
        enviar("PUT", "/api/catalogo/combos/{id}",
                "{\"nombre\":\"Lunes\",\"cantidad\":12,\"precio\":1600000,\"tarifaIds\":[%d],\"dias\":[\"LUNES\"],\"version\":0}"
                        .formatted(comunId()), id)
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/catalogo/combos").with(duenio))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].dias", contains("MONDAY")))
                .andExpect(jsonPath("$[0].version").value(0));
    }

    @Test
    void cotizar_usa_solo_los_combos_del_dia_sin_aviso() throws Exception {
        preciarComun(COMUN);
        long carne = crearProducto("Carne");
        long martes = leer(crearComboDeDias("Docena martes", 12, 1_400_000, "[\"TUESDAY\"]", comunId()), "$.id");
        long siempre = leer(crearCombo("Docena", 12, 1_600_000, comunId()), "$.id");

        cotizarEl("\"TUESDAY\"", linea(carne, 12))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1_400_000))
                .andExpect(jsonPath("$.combos[0].comboId").value(martes))
                .andExpect(jsonPath("$.limiteSuperado").value(false));
        cotizarEl("\"WEDNESDAY\"", linea(carne, 12))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1_600_000))
                .andExpect(jsonPath("$.totalSinCombo").value(12 * COMUN))
                .andExpect(jsonPath("$.combos", hasSize(1)))
                .andExpect(jsonPath("$.combos[0].comboId").value(siempre))
                .andExpect(jsonPath("$.limiteSuperado").value(false));
        cotizarEl("\"FUNDAY\"", linea(carne, 12)).andExpect(status().isBadRequest());
    }

    @Test
    void cotizar_sin_dia_simula_el_dia_de_negocio_de_hoy() throws Exception {
        preciarComun(COMUN);
        long carne = crearProducto("Carne");
        java.time.DayOfWeek hoy = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires")).getDayOfWeek();
        crearComboDeDias("Hoy", 12, 1_400_000, "[\"%s\"]".formatted(hoy), comunId()).andExpect(status().isCreated());
        crearComboDeDias("Mañana", 12, 1_000_000, "[\"%s\"]".formatted(hoy.plus(1)), comunId())
                .andExpect(status().isCreated());

        cotizarEl("null", linea(carne, 12))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1_400_000))
                .andExpect(jsonPath("$.combos[0].nombre").value("Hoy"));
    }

    @Test
    void puerto_precios_pedidos_usa_solo_los_combos_del_dia_del_pedido() throws Exception {
        preciarComun(COMUN);
        long carne = crearProducto("Carne");
        long viernes = leer(crearComboDeDias("Docena viernes", 12, 1_400_000, "[\"FRIDAY\"]", comunId()), "$.id");
        List<CantidadProducto> doce = List.of(new CantidadProducto(carne, 12));

        PrecioOptimo elViernes = preciosPedidos.precioDe(doce, true, LocalDate.of(2026, 11, 20));
        assertThat(elViernes.total()).isEqualTo(1_400_000);
        assertThat(elViernes.combos()).containsExactly(new ComboAplicado(viernes, "Docena viernes", 12, 1_400_000L, 1));
        PrecioOptimo elSabado = preciosPedidos.precioDe(doce, true, LocalDate.of(2026, 11, 21));
        assertThat(elSabado.total()).isEqualTo(12 * COMUN);
        assertThat(elSabado.combos()).isEmpty();
    }

    // ---------- margins (S6) ----------

    @Test
    void margen_de_contribucion_por_producto_y_rango_por_combo() throws Exception {
        preciarComun(COMUN);
        long lomo = lomo();
        long[] insumos = insumosConCosto();
        long carne = productoConCosto("Carne", insumos[0], insumos[1], 100);     // 200 + 1000 = 1200
        long lomoProducto = productoConCosto("Lomo", insumos[0], insumos[1], 150); // 200 + 1500 = 1700
        asignar(lomoProducto, lomo).andExpect(status().isOk());
        crearCombo("2,5 docenas con lomo", 30, 4_000_000, comunId(), lomo).andExpect(status().isCreated());
        crearCombo("2,5 docenas sin lomo", 30, 3_500_000, comunId()).andExpect(status().isCreated());

        mvc.perform(get("/api/catalogo/margenes").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[*].nombre", contains("Carne", "Lomo")))
                .andExpect(jsonPath("$.productos[0].productoId").value(carne))
                .andExpect(jsonPath("$.productos[0].tarifaNombre").value("Común"))
                .andExpect(jsonPath("$.productos[0].costoUnidad").value(1_200))
                .andExpect(jsonPath("$.productos[0].margen.unidad").value(COMUN - 1_200))
                .andExpect(jsonPath("$.productos[0].margen.mediaDocena").value(6 * (COMUN - 1_200)))
                .andExpect(jsonPath("$.productos[0].margen.docena").value(12 * (COMUN - 1_200)))
                .andExpect(jsonPath("$.productos[1].tarifaNombre").value("Lomo"))
                .andExpect(jsonPath("$.productos[1].margen.unidad").value(LOMO - 1_700))
                .andExpect(jsonPath("$.combos[0].nombre").value("2,5 docenas con lomo"))
                .andExpect(jsonPath("$.combos[0].productosAdmitidos").value(2))
                .andExpect(jsonPath("$.combos[0].rango.minimo").value(4_000_000 - 30 * 1_700))
                .andExpect(jsonPath("$.combos[0].rango.maximo").value(4_000_000 - 30 * 1_200))
                .andExpect(jsonPath("$.combos[1].productosAdmitidos").value(1))
                .andExpect(jsonPath("$.combos[1].rango.minimo").value(3_500_000 - 30 * 1_200))
                .andExpect(jsonPath("$.combos[1].rango.maximo").value(3_500_000 - 30 * 1_200));
    }

    @Test
    void sin_receta_o_sin_precio_no_hay_margen() throws Exception {
        crearProducto("Humita");
        crearCombo("Docena", 12, 1_000_000, comunId()).andExpect(status().isCreated());

        mvc.perform(get("/api/catalogo/margenes").with(duenio))
                .andExpect(jsonPath("$.productos[0].estadoCosto").value("SIN_RECETA"))
                .andExpect(jsonPath("$.productos[0].precioUnidad").value(nullValue()))
                .andExpect(jsonPath("$.productos[0].margen").value(nullValue()))
                .andExpect(jsonPath("$.combos[0].productosAdmitidos").value(1))
                .andExpect(jsonPath("$.combos[0].productosSinCosto").value(1))
                .andExpect(jsonPath("$.combos[0].rango").value(nullValue()));
    }

    // ---------- quotes (S4, S5) ----------

    @Test
    void surtida_suma_cada_empanada_con_su_tarifa() throws Exception {
        preciarComun(COMUN);
        long lomo = lomo();
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");
        long lomoProducto = crearProducto("Lomo");
        asignar(lomoProducto, lomo).andExpect(status().isOk());

        cotizar(null, String.join(",", linea(lomoProducto, 3), linea(carne, 5), linea(pollo, 4), linea(carne, 4)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3 * LOMO + 13 * COMUN))
                .andExpect(jsonPath("$.totalSinCombo").value(3 * LOMO + 13 * COMUN))
                .andExpect(jsonPath("$.comboId").value(nullValue()))
                .andExpect(jsonPath("$.lineas[*].nombre", contains("Lomo", "Carne", "Pollo")))
                .andExpect(jsonPath("$.lineas[1].cantidad").value(9))
                .andExpect(jsonPath("$.lineas[1].subtotal").value(9 * COMUN))
                .andExpect(jsonPath("$.lineas[0].tarifaNombre").value("Lomo"));
    }

    @Test
    void combo_cobra_su_precio_si_las_empanadas_entran() throws Exception {
        preciarComun(COMUN);
        long lomo = lomo();
        long carne = crearProducto("Carne");
        long lomoProducto = crearProducto("Lomo");
        asignar(lomoProducto, lomo).andExpect(status().isOk());
        long conLomo = leer(crearCombo("Con lomo", 12, 1_900_000, comunId(), lomo), "$.id");
        long sinLomo = leer(crearCombo("Sin lomo", 12, 1_600_000, comunId()), "$.id");

        cotizar(conLomo, String.join(",", linea(lomoProducto, 2), linea(carne, 10)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1_900_000))
                .andExpect(jsonPath("$.totalSinCombo").value(2 * LOMO + 10 * COMUN))
                .andExpect(jsonPath("$.comboNombre").value("Con lomo"));

        cotizar(sinLomo, String.join(",", linea(lomoProducto, 2), linea(carne, 10)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El combo 'Sin lomo' no admite empanadas de la tarifa 'Lomo' (Lomo)"));
        cotizar(sinLomo, linea(carne, 11))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El combo 'Sin lomo' lleva 12 empanadas y elegiste 11"));
    }

    // ---------- automatic combos (S12 of pedidos-comanda) ----------

    @Test
    void cotizar_sin_combo_aplica_los_combos_mas_baratos() throws Exception {
        preciarComun(COMUN);
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");
        long docena = leer(crearCombo("Docena", 12, 1_600_000, comunId()), "$.id");

        cotizar(null, String.join(",", linea(carne, 14), linea(pollo, 11)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2 * 1_600_000 + COMUN))
                .andExpect(jsonPath("$.totalSinCombo").value(25 * COMUN))
                .andExpect(jsonPath("$.comboId").value(nullValue()))
                .andExpect(jsonPath("$.combos", hasSize(1)))
                .andExpect(jsonPath("$.combos[0].comboId").value(docena))
                .andExpect(jsonPath("$.combos[0].nombre").value("Docena"))
                .andExpect(jsonPath("$.combos[0].veces").value(2))
                .andExpect(jsonPath("$.limiteSuperado").value(false))
                .andExpect(jsonPath("$.lineas[0].subtotal").value(14 * COMUN));
    }

    @Test
    void cotizar_sin_combo_elige_con_o_sin_lomo_segun_el_pedido() throws Exception {
        preciarComun(COMUN);
        long lomo = lomo();
        long carne = crearProducto("Carne");
        long lomoProducto = crearProducto("Lomo");
        asignar(lomoProducto, lomo).andExpect(status().isOk());
        long conLomo = leer(crearCombo("2,5 docenas con lomo", 30, 4_000_000, comunId(), lomo), "$.id");
        long sinLomo = leer(crearCombo("2,5 docenas sin lomo", 30, 3_500_000, comunId()), "$.id");

        cotizar(null, String.join(",", linea(lomoProducto, 2), linea(carne, 28)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4_000_000))
                .andExpect(jsonPath("$.totalSinCombo").value(2 * LOMO + 28 * COMUN))
                .andExpect(jsonPath("$.combos[0].comboId").value(conLomo));
        cotizar(null, linea(carne, 30))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3_500_000))
                .andExpect(jsonPath("$.combos[0].comboId").value(sinLomo));

        // An inactive combo is never applied.
        enviar("POST", "/api/catalogo/combos/{id}/desactivar", "", sinLomo).andExpect(status().isNoContent());
        cotizar(null, linea(carne, 30))
                .andExpect(jsonPath("$.total").value(4_000_000))
                .andExpect(jsonPath("$.combos[0].comboId").value(conLomo));
    }

    @Test
    void cotizar_con_combo_elegido_sigue_igual_y_lo_informa_en_combos() throws Exception {
        preciarComun(COMUN);
        long carne = crearProducto("Carne");
        long caro = leer(crearCombo("Docena cara", 12, 1_900_000, comunId()), "$.id");

        cotizar(caro, linea(carne, 12))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1_900_000))
                .andExpect(jsonPath("$.comboId").value(caro))
                .andExpect(jsonPath("$.combos[0].comboId").value(caro))
                .andExpect(jsonPath("$.combos[0].veces").value(1));
        // Without choosing it, a combo dearer than by unit is not applied.
        cotizar(null, linea(carne, 12))
                .andExpect(jsonPath("$.total").value(12 * COMUN))
                .andExpect(jsonPath("$.combos", hasSize(0)));
    }

    @Test
    void puerto_precios_pedidos_aplica_combos_o_cobra_por_unidad() throws Exception {
        preciarComun(COMUN);
        long lomo = lomo();
        long carne = crearProducto("Carne");
        long lomoProducto = crearProducto("Lomo");
        asignar(lomoProducto, lomo).andExpect(status().isOk());
        long docena = leer(crearCombo("Docena", 12, 1_600_000, comunId()), "$.id");

        PrecioOptimo optimo = preciosPedidos.precioDe(List.of(
                new CantidadProducto(carne, 13), new CantidadProducto(lomoProducto, 1)), true, HOY);
        assertThat(optimo.total()).isEqualTo(1_600_000 + COMUN + LOMO);
        assertThat(optimo.totalPorUnidad()).isEqualTo(13 * COMUN + LOMO);
        assertThat(optimo.combos()).containsExactly(new ComboAplicado(docena, "Docena", 12, 1_600_000L, 1));
        assertThat(optimo.lineas()).containsExactly(
                new LineaPrecioOptimo(carne, comunId(), 13, 1, COMUN, COMUN),
                new LineaPrecioOptimo(lomoProducto, lomo, 1, 1, LOMO, LOMO));
        assertThat(optimo.limiteSuperado()).isFalse();

        PrecioOptimo porUnidad = preciosPedidos.precioDe(List.of(new CantidadProducto(carne, 13)), false, HOY);
        assertThat(porUnidad.total()).isEqualTo(13 * COMUN);
        assertThat(porUnidad.combos()).isEmpty();
        assertThat(porUnidad.lineas()).containsExactly(new LineaPrecioOptimo(carne, comunId(), 13, 13, COMUN, 13 * COMUN));
    }

    @Test
    void puerto_precios_pedidos_rechaza_como_cotizar() throws Exception {
        long carne = crearProducto("Carne");

        assertThatThrownBy(() -> preciosPedidos.precioDe(List.of(new CantidadProducto(carne, 1)), true, HOY))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("La tarifa 'Común' todavía no tiene precio");
        preciarComun(COMUN);
        assertThatThrownBy(() -> preciosPedidos.precioDe(List.of(new CantidadProducto(999_999L, 1)), true, HOY))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("No existe el producto 999999");
        assertThatThrownBy(() -> preciosPedidos.precioDe(List.of(new CantidadProducto(carne, 0)), true, HOY))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La cantidad tiene que ser mayor a 0");
        assertThatThrownBy(() -> preciosPedidos.precioDe(List.of(), true, HOY))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Elegí al menos una empanada");
        enviar("POST", "/api/productos/{id}/desactivar", "", carne).andExpect(status().isNoContent());
        assertThatThrownBy(() -> preciosPedidos.precioDe(List.of(new CantidadProducto(carne, 1)), true, HOY))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("El producto 'Carne' está inactivo");
    }

    @Test
    void cotizar_sin_precio_o_con_producto_invalido_falla() throws Exception {
        long carne = crearProducto("Carne");

        cotizar(null, linea(carne, 1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La tarifa 'Común' todavía no tiene precio"));
        preciarComun(COMUN);
        cotizar(null, linea(999_999, 1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No existe el producto 999999"));
        cotizar(null, linea(carne, 0)).andExpect(status().isBadRequest());
        cotizar(null, "").andExpect(status().isBadRequest());
        enviar("POST", "/api/productos/{id}/desactivar", "", carne).andExpect(status().isNoContent());
        cotizar(null, linea(carne, 1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El producto 'Carne' está inactivo"));
    }
}
