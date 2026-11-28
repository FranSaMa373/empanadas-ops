package com.sanmartin.empanadas_backend.productos;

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
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProductosApiTest {

    private static final String DUENIO_EMAIL = "duenio@productos.test";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired RecetasProductos recetasProductos;

    private final RequestPostProcessor duenio = user(DUENIO_EMAIL).roles("DUENIO");
    private final RequestPostProcessor empleado = user("empleado@productos.test").roles("EMPLEADO");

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

    private long idDe(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long versionDe(long productoId) throws Exception {
        String body = detalle(productoId).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.version")).longValue();
    }

    private long crearInsumo(String nombre, String unidadBase) throws Exception {
        return idDe(mvc.perform(post("/api/insumos").with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"%s\",\"unidadBase\":\"%s\"}".formatted(nombre, unidadBase)))
                .andExpect(status().isCreated()));
    }

    private void comprar(long insumoId, String cantidad, String unidad, long costoCentavos) throws Exception {
        mvc.perform(post("/api/compras").with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fecha":"%s","proveedor":"Mayorista","items":[
                                  {"insumoId":%d,"cantidad":%s,"unidad":"%s","costoCentavos":%d}]}
                                """.formatted(HOY, insumoId, cantidad, unidad, costoCentavos)))
                .andExpect(status().isCreated());
    }

    private ResultActions crearProducto(String nombre) throws Exception {
        return mvc.perform(post("/api/productos").with(duenio).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"%s\"}".formatted(nombre)));
    }

    private ResultActions crearProducto(String nombre, String nombreCorto) throws Exception {
        return mvc.perform(post("/api/productos").with(duenio).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"%s\",\"nombreCorto\":\"%s\"}".formatted(nombre, nombreCorto)));
    }

    private ResultActions editar(long productoId, String cuerpo) throws Exception {
        return mvc.perform(put("/api/productos/{id}", productoId).with(duenio).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    /** PUT /api/productos/orden-comanda: no Idempotency-Key, like the other PUTs it is idempotent by nature. */
    private ResultActions ordenarComanda(Long... ids) throws Exception {
        return mvc.perform(put("/api/productos/orden-comanda").with(duenio).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ids\":[%s]}".formatted(java.util.Arrays.stream(ids).map(String::valueOf)
                        .collect(java.util.stream.Collectors.joining(",")))));
    }

    private ResultActions comanda() throws Exception {
        return mvc.perform(get("/api/productos/orden-comanda").with(duenio));
    }

    /** {@code ingredientes} as JSON pairs, e.g. {@code {"insumoId":1,"cantidad":100}}. */
    private ResultActions definirReceta(long productoId, int rinde, long version, String... ingredientes) throws Exception {
        return mvc.perform(put("/api/productos/{id}/receta", productoId).with(duenio).with(csrf()).with(nuevaClave())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rinde\":%d,\"version\":%d,\"ingredientes\":[%s]}"
                        .formatted(rinde, version, String.join(",", ingredientes))));
    }

    private static String ing(long insumoId, String cantidad) {
        return "{\"insumoId\":%d,\"cantidad\":%s}".formatted(insumoId, cantidad);
    }

    private ResultActions detalle(long productoId) throws Exception {
        return mvc.perform(get("/api/productos/{id}", productoId).with(duenio));
    }

    // ---------- security ----------

    @Test
    void anonimo_recibe_401_y_empleado_403() throws Exception {
        mvc.perform(get("/api/productos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/productos").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(post("/api/productos").with(empleado).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Carne\"}"))
                .andExpect(status().isForbidden());
    }

    // ---------- products ----------

    @Test
    void crear_un_producto_sin_receta() throws Exception {
        crearProducto("  Carne ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Carne"))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.receta").value(nullValue()))
                .andExpect(jsonPath("$.estadoCosto").value("SIN_RECETA"))
                .andExpect(jsonPath("$.costoCentavos").value(nullValue()));
    }

    @Test
    void nombre_duplicado_sin_distinguir_mayusculas_es_409_y_no_crea_nada() throws Exception {
        crearProducto("Carne").andExpect(status().isCreated());

        crearProducto("CARNE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un producto llamado 'CARNE'"));
        crearProducto("  ").andExpect(status().isBadRequest());

        mvc.perform(get("/api/productos").with(duenio)).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void renombrar_controla_version_y_duplicados() throws Exception {
        long carne = idDe(crearProducto("Carne"));
        crearProducto("Pollo").andExpect(status().isCreated());
        long version = versionDe(carne);

        mvc.perform(put("/api/productos/{id}", carne).with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"pollo\",\"version\":%d}".formatted(version)))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/productos/{id}", carne).with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Carne suave\",\"version\":%d}".formatted(version + 7)))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/productos/{id}", carne).with(duenio).with(csrf()).with(nuevaClave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Carne suave\",\"version\":%d}".formatted(version)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Carne suave"))
                .andExpect(jsonPath("$.version").value(version + 1));
    }

    @Test
    void desactivar_lo_oculta_del_listado_por_defecto() throws Exception {
        long carne = idDe(crearProducto("Carne"));
        crearProducto("Pollo");

        mvc.perform(post("/api/productos/{id}/desactivar", carne).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/productos/{id}/desactivar", carne).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/productos").with(duenio))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Pollo")));
        mvc.perform(get("/api/productos").param("estado", "INACTIVOS").with(duenio))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Carne")));
        mvc.perform(get("/api/productos").param("estado", "TODOS").with(duenio))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Carne", "Pollo")));
        mvc.perform(get("/api/productos").param("estado", "OTRO").with(duenio))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/productos/{id}/reactivar", carne).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/productos").with(duenio)).andExpect(jsonPath("$.total").value(2));
    }

    @Test
    void listado_paginado_y_con_busqueda() throws Exception {
        crearProducto("Carne");
        crearProducto("Carne picante");
        crearProducto("Pollo");

        mvc.perform(get("/api/productos").param("texto", "carne").with(duenio))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Carne", "Carne picante")));
        mvc.perform(get("/api/productos").param("tamanio", "2").param("pagina", "1").with(duenio))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Pollo")))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2));
        mvc.perform(get("/api/productos").param("tamanio", "101").with(duenio))
                .andExpect(status().isBadRequest());
    }

    @Test
    void producto_inexistente_es_404() throws Exception {
        detalle(999_999).andExpect(status().isNotFound());
    }

    // ---------- recipe and cost ----------

    @Test
    void costo_incompleto_hasta_que_todos_los_insumos_tienen_compra() throws Exception {
        long tapa = crearInsumo("Tapa", "UNIDAD");
        long queso = crearInsumo("Queso", "GRAMO");
        long producto = idDe(crearProducto("Queso"));
        comprar(tapa, "12", "UNIDAD", 2400); // 200 c/u

        definirReceta(producto, 1, versionDe(producto), ing(tapa, "1"), ing(queso, "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCosto").value("INCOMPLETO"))
                .andExpect(jsonPath("$.costoCentavos").value(nullValue()))
                .andExpect(jsonPath("$.insumosSinCosto").value(1));

        comprar(queso, "1", "KILOGRAMO", 10000); // 10 c/g

        // 1 tapa x 200 + 100 g x 10 = 1200 centavos per empanada
        mvc.perform(get("/api/productos").with(duenio))
                .andExpect(jsonPath("$.contenido[0].estadoCosto").value("COMPLETO"))
                .andExpect(jsonPath("$.contenido[0].costoCentavos").value(1200))
                .andExpect(jsonPath("$.contenido[0].cantidadIngredientes").value(2))
                .andExpect(jsonPath("$.contenido[0].insumosSinCosto").value(0));
        detalle(producto)
                .andExpect(jsonPath("$.receta.rinde").value(1))
                .andExpect(jsonPath("$.receta.ingredientes", hasSize(2)))
                .andExpect(jsonPath("$.receta.ingredientes[1].nombre").value("Queso"))
                .andExpect(jsonPath("$.receta.ingredientes[1].unidadBase").value("GRAMO"))
                .andExpect(jsonPath("$.receta.ingredientes[1].cantidad").value(100))
                .andExpect(jsonPath("$.receta.ingredientes[1].subtotalCentavos").value(1000))
                .andExpect(jsonPath("$.receta.ingredientes[1].insumoActivo").value(true))
                .andExpect(jsonPath("$.costoCentavos").value(1200));
    }

    @Test
    void por_tanda_divide_por_el_rinde() throws Exception {
        long carne = crearInsumo("Carne picada", "GRAMO");
        comprar(carne, "5", "KILOGRAMO", 5500); // 1,1 c/g
        long producto = idDe(crearProducto("Carne"));

        // 5000 g x 1,1 = 5500 por tanda / 12 = 458,33 -> 458
        definirReceta(producto, 12, versionDe(producto), ing(carne, "5000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.costoCentavos").value(458));
    }

    @Test
    void redefinir_reemplaza_la_receta_y_quitarla_vuelve_a_sin_receta() throws Exception {
        long tapa = crearInsumo("Tapa", "UNIDAD");
        long queso = crearInsumo("Queso", "GRAMO");
        comprar(queso, "1", "KILOGRAMO", 10000);
        long producto = idDe(crearProducto("Queso"));
        definirReceta(producto, 1, versionDe(producto), ing(tapa, "1"), ing(queso, "100"));

        definirReceta(producto, 1, versionDe(producto), ing(queso, "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receta.ingredientes", hasSize(1)))
                .andExpect(jsonPath("$.costoCentavos").value(500));

        mvc.perform(delete("/api/productos/{id}/receta", producto).param("version", String.valueOf(versionDe(producto)))
                        .with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receta").value(nullValue()))
                .andExpect(jsonPath("$.estadoCosto").value("SIN_RECETA"));
        mvc.perform(delete("/api/productos/{id}/receta", producto).param("version", String.valueOf(versionDe(producto)))
                        .with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from receta_ingrediente", Integer.class)).isZero();
    }

    @Test
    void recetas_invalidas_se_rechazan_sin_cambiar_nada() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long viejo = crearInsumo("Queso viejo", "GRAMO");
        mvc.perform(post("/api/insumos/{id}/desactivar", viejo).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());
        long producto = idDe(crearProducto("Queso"));
        definirReceta(producto, 1, versionDe(producto), ing(queso, "100")).andExpect(status().isOk());
        long version = versionDe(producto);

        definirReceta(producto, 1, version, ing(999_999, "1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No existe el insumo 999999"));
        definirReceta(producto, 1, version, ing(viejo, "1")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El insumo 'Queso viejo' está inactivo"));
        definirReceta(producto, 1, version, ing(queso, "1"), ing(queso, "2")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Un insumo aparece más de una vez en la receta"));
        definirReceta(producto, 0, version, ing(queso, "1")).andExpect(status().isBadRequest());
        definirReceta(producto, 1, version, ing(queso, "0")).andExpect(status().isBadRequest());
        definirReceta(producto, 1, version).andExpect(status().isBadRequest());
        definirReceta(producto, 1, version - 1, ing(queso, "200")).andExpect(status().isConflict());

        detalle(producto)
                .andExpect(jsonPath("$.version").value(version))
                .andExpect(jsonPath("$.receta.ingredientes", hasSize(1)))
                .andExpect(jsonPath("$.receta.ingredientes[0].cantidad").value(100));
    }

    @Test
    void la_receta_marca_un_insumo_desactivado_despues() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long producto = idDe(crearProducto("Queso"));
        definirReceta(producto, 1, versionDe(producto), ing(queso, "100")).andExpect(status().isOk());

        mvc.perform(post("/api/insumos/{id}/desactivar", queso).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());

        detalle(producto).andExpect(jsonPath("$.receta.ingredientes[0].insumoActivo").value(false));
    }

    @Test
    void un_producto_inactivo_no_cambia_su_receta() throws Exception {
        long queso = crearInsumo("Queso", "GRAMO");
        long producto = idDe(crearProducto("Queso"));
        mvc.perform(post("/api/productos/{id}/desactivar", producto).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());

        definirReceta(producto, 1, versionDe(producto), ing(queso, "100"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El producto 'Queso' está inactivo"));
    }

    // ---------- orden-columnas S3: products sort by name only ----------

    @Test
    void ordena_por_nombre_en_ambos_sentidos_y_por_defecto_ascendente() throws Exception {
        crearProducto("carne");
        crearProducto("Pollo");
        crearProducto("Humita");

        mvc.perform(get("/api/productos").with(duenio))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("carne", "Humita", "Pollo")));
        mvc.perform(get("/api/productos").param("orden", "nombre,asc").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].nombre", contains("carne", "Humita", "Pollo")));
        mvc.perform(get("/api/productos").param("orden", "nombre,desc").with(duenio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Pollo", "Humita", "carne")));
        mvc.perform(get("/api/productos").param("orden", "nombre,desc").param("tamanio", "2").param("pagina", "1")
                        .with(duenio))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("carne")));
        mvc.perform(get("/api/productos").param("orden", "nombre,desc").param("texto", "o").with(duenio))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Pollo")));
    }

    @Test
    void el_costo_y_los_ingredientes_no_se_ordenan_y_un_orden_desconocido_da_400() throws Exception {
        for (String orden : new String[] {"costo,desc", "costoPorUnidad,asc", "cantidadIngredientes,asc",
                "nombre,arriba", "nombre"}) {
            mvc.perform(get("/api/productos").param("orden", orden).with(duenio))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("orden")));
        }
    }

    // ---------- pedidos S13, D6: short name and order of the comanda ----------

    @Test
    void crear_con_nombre_corto_y_va_ultimo_en_la_comanda() throws Exception {
        crearProducto("Pollo").andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombreCorto").value(nullValue()))
                .andExpect(jsonPath("$.ordenComanda").value(1));
        crearProducto("Jamón y queso", "  JyQ ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Jamón y queso"))
                .andExpect(jsonPath("$.nombreCorto").value("JyQ"))
                .andExpect(jsonPath("$.ordenComanda").value(2));
        crearProducto("Carne", "   ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombreCorto").value(nullValue()))
                .andExpect(jsonPath("$.ordenComanda").value(3));

        crearProducto("Carne picante", "Carne picante").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El nombre corto puede tener hasta 12 letras"));

        mvc.perform(get("/api/productos").with(duenio))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.contenido[*].nombre", contains("Carne", "Jamón y queso", "Pollo")))
                .andExpect(jsonPath("$.contenido[1].nombreCorto").value("JyQ"))
                .andExpect(jsonPath("$.contenido[*].ordenComanda", contains(3, 2, 1)));
    }

    @Test
    void editar_cambia_el_nombre_corto_con_control_de_version() throws Exception {
        long jyq = idDe(crearProducto("Jamón y queso"));
        long version = versionDe(jyq);

        editar(jyq, "{\"nombre\":\"Jamón y queso\",\"nombreCorto\":\"JyQ\",\"version\":%d}".formatted(version + 3))
                .andExpect(status().isConflict());
        editar(jyq, "{\"nombre\":\"Jamón y queso\",\"nombreCorto\":\"Jamón y queso\",\"version\":%d}".formatted(version))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El nombre corto puede tener hasta 12 letras"));
        detalle(jyq).andExpect(jsonPath("$.version").value(version))
                .andExpect(jsonPath("$.nombreCorto").value(nullValue()));

        editar(jyq, "{\"nombre\":\"Jamón y queso\",\"nombreCorto\":\" JyQ \",\"version\":%d}".formatted(version))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreCorto").value("JyQ"))
                .andExpect(jsonPath("$.ordenComanda").value(1))
                .andExpect(jsonPath("$.version").value(version + 1));

        // PUT replaces: without nombreCorto the comanda goes back to the full name.
        editar(jyq, "{\"nombre\":\"Jamón y queso\",\"version\":%d}".formatted(version + 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreCorto").value(nullValue()));
    }

    @Test
    void reordenar_la_comanda() throws Exception {
        long pollo = idDe(crearProducto("Pollo"));
        long jyq = idDe(crearProducto("Jamón y queso", "JyQ"));
        long carne = idDe(crearProducto("Carne"));
        long humita = idDe(crearProducto("Humita"));
        mvc.perform(post("/api/productos/{id}/desactivar", humita).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());

        ordenarComanda(jyq, carne, pollo).andExpect(status().isNoContent());
        ordenarComanda(jyq, carne, pollo).andExpect(status().isNoContent()); // idempotent

        comanda().andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains((int) jyq, (int) carne, (int) pollo)))
                .andExpect(jsonPath("$[*].nombreCorto", contains("JyQ", "Carne", "Pollo")))
                .andExpect(jsonPath("$[*].nombre", contains("Jamón y queso", "Carne", "Pollo")))
                .andExpect(jsonPath("$[*].orden", contains(1, 2, 3)));
        detalle(pollo).andExpect(jsonPath("$.ordenComanda").value(3));

        // A new product goes after every other one.
        long verdura = idDe(crearProducto("Verdura"));
        comanda().andExpect(jsonPath("$[*].id", contains((int) jyq, (int) carne, (int) pollo, (int) verdura)));
    }

    @Test
    void reordenar_exige_cada_producto_activo_una_vez_y_si_no_es_400_sin_cambiar_nada() throws Exception {
        long pollo = idDe(crearProducto("Pollo"));
        long carne = idDe(crearProducto("Carne"));
        long humita = idDe(crearProducto("Humita"));
        mvc.perform(post("/api/productos/{id}/desactivar", humita).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());
        long versionPollo = versionDe(pollo);

        ordenarComanda(carne).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Falta el producto 'Pollo' en el orden de la comanda"));
        ordenarComanda(carne, pollo, 999_999L).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El producto 999999 no existe o está inactivo"));
        ordenarComanda(carne, pollo, humita).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El producto %d no existe o está inactivo".formatted(humita)));
        ordenarComanda(carne, pollo, carne).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El producto %d aparece más de una vez".formatted(carne)));
        mvc.perform(put("/api/productos/orden-comanda").with(duenio).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        comanda().andExpect(jsonPath("$[*].id", contains((int) pollo, (int) carne)));
        detalle(pollo).andExpect(jsonPath("$.version").value(versionPollo));
    }

    @Test
    void ordenar_la_comanda_es_del_duenio() throws Exception {
        mvc.perform(get("/api/productos/orden-comanda").with(empleado)).andExpect(status().isForbidden());
        mvc.perform(put("/api/productos/orden-comanda").with(empleado).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ids\":[]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void el_puerto_da_los_activos_en_orden_de_comanda_con_el_nombre_si_no_hay_corto() throws Exception {
        long pollo = idDe(crearProducto("Pollo"));
        long jyq = idDe(crearProducto("Jamón y queso", "JyQ"));
        long carne = idDe(crearProducto("Carne"));
        mvc.perform(post("/api/productos/{id}/desactivar", carne).with(duenio).with(csrf()).with(nuevaClave()))
                .andExpect(status().isNoContent());
        ordenarComanda(jyq, pollo).andExpect(status().isNoContent());

        assertThat(recetasProductos.productosDeComanda()).containsExactly(
                new ProductoDeComanda(jyq, "Jamón y queso", "JyQ", 1),
                new ProductoDeComanda(pollo, "Pollo", "Pollo", 2));
    }
}
