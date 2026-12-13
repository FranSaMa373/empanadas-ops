package com.sanmartin.empanadas_backend.demo;

import com.sanmartin.empanadas_backend.TestcontainersConfiguration;
import com.sanmartin.empanadas_backend.shared.config.ClockConfig;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import java.time.Clock;
import org.springframework.transaction.support.TransactionTemplate;
import com.sanmartin.empanadas_backend.usuarios.CuentasDemo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The demo data (S2), loaded on a freshly migrated database when the app is ready, under the same
 * {@code prod,demo} profiles as the demo backend. A second "ready" (a restart) loads nothing again; a
 * database that already has business data but no marker is never mixed with fictitious data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "demo"})
@Import(TestcontainersConfiguration.class)
class CargaDemoTest {

    private static final List<String> TABLAS = List.of("usuario", "insumo", "compra", "compra_item", "producto",
            "receta", "receta_ingrediente", "tarifa", "producto_tarifa", "combo", "combo_tarifa", "costo_fijo",
            "costo_fijo_monto", "jornada_intervalo", "pedido", "pedido_linea", "pedido_combo", "pedido_numero_dia",
            "cierre_caja", "movimiento_stock", "saldo_stock", "configuracion");

    @Autowired JdbcTemplate jdbc;
    @Autowired org.springframework.transaction.PlatformTransactionManager transacciones;
    @Autowired MockMvc mvc;
    @Autowired ConfigurableApplicationContext context;

    LocalDate hoy;

    @BeforeEach
    void preparar() {
        hoy = LocalDate.now(ClockConfig.ZONA_NEGOCIO);
    }

    @Test
    void al_arrancar_carga_cada_area_con_datos_ficticios() {
        assertThat(contar("SELECT count(*) FROM configuracion WHERE clave = 'demo.datos_cargados'")).isEqualTo(1);

        // Supplies with units, bought over ~3 months from 3–4 wholesalers, at rising prices.
        assertThat(contar("SELECT count(*) FROM insumo")).isBetween(15L, 25L);
        assertThat(contar("SELECT count(DISTINCT unidad_base) FROM insumo")).isEqualTo(3);
        assertThat(contar("SELECT count(*) FROM insumo WHERE costo_unitario IS NULL")).isZero();
        assertThat(contar("SELECT count(DISTINCT proveedor) FROM compra")).isBetween(3L, 4L);
        assertThat(contar("SELECT count(*) FROM compra WHERE proveedor ILIKE '%diarco%'")).isZero();
        assertThat(jdbc.queryForObject("SELECT min(fecha) FROM compra", LocalDate.class))
                .isBeforeOrEqualTo(hoy.minusDays(75));
        assertThat(contar("SELECT count(*) FROM compra WHERE NOT anulada")).isGreaterThanOrEqualTo(20);
        assertThat(contar("SELECT count(*) FROM compra WHERE reemplaza_a IS NOT NULL")).isGreaterThanOrEqualTo(1);
        assertThat(contar("SELECT count(*) FROM compra WHERE anulada AND codigo NOT IN "
                + "(SELECT codigo FROM compra WHERE NOT anulada)")).isGreaterThanOrEqualTo(1);
        assertThat(contar("SELECT count(*) FROM compra c WHERE total_centavos <> "
                + "(SELECT sum(costo_centavos) FROM compra_item i WHERE i.compra_id = c.id)")).isZero();
        BigDecimal primero = costoUnitario("ASC");
        BigDecimal ultimo = costoUnitario("DESC");
        assertThat(ultimo).as("la carne sube").isGreaterThan(primero);

        // Recipes, catalog, fixed costs, opening hours.
        assertThat(contar("SELECT count(*) FROM producto WHERE activo")).isBetween(8L, 10L);
        assertThat(contar("SELECT count(*) FROM producto p WHERE NOT EXISTS "
                + "(SELECT 1 FROM receta r WHERE r.producto_id = p.id)")).isZero();
        assertThat(contar("SELECT count(*) FROM receta_ingrediente")).isGreaterThanOrEqualTo(30);
        assertThat(contar("SELECT count(*) FROM tarifa WHERE activo AND precio_unidad IS NOT NULL")).isEqualTo(2);
        assertThat(contar("SELECT count(*) FROM producto_tarifa")).isGreaterThanOrEqualTo(1);
        assertThat(contar("SELECT count(*) FROM combo WHERE activo")).isBetween(2L, 3L);
        assertThat(jdbc.queryForList("SELECT DISTINCT categoria FROM costo_fijo", String.class))
                .contains("ALQUILER", "SERVICIOS", "SUELDOS");
        assertThat(contar("SELECT count(*) FROM costo_fijo_monto"))
                .isGreaterThan(contar("SELECT count(*) FROM costo_fijo"));
        assertThat(jdbc.queryForList("SELECT DISTINCT dia FROM jornada_intervalo ORDER BY dia", Integer.class))
                .containsExactly(4, 5, 6, 7);

        // Orders of the last ~4 weeks on open days, in every state, paid with both methods.
        assertThat(jdbc.queryForObject("SELECT min(fecha) FROM pedido", LocalDate.class))
                .isBetween(hoy.minusDays(35), hoy.minusDays(20));
        List<LocalDate> dias = jdbc.queryForList("SELECT DISTINCT fecha FROM pedido WHERE fecha < ?", LocalDate.class, hoy);
        assertThat(dias).hasSizeGreaterThanOrEqualTo(12);
        assertThat(dias).allSatisfy(d -> assertThat(d.getDayOfWeek())
                .isIn(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
        assertThat(jdbc.queryForList("SELECT DISTINCT estado FROM pedido", String.class))
                .contains("TOMADO", "EN_PREPARACION", "PARA_RETIRAR", "RETIRADO", "CANCELADO");
        assertThat(jdbc.queryForList("SELECT DISTINCT medio_pago FROM pedido WHERE pago = 'PAGADO'", String.class))
                .containsExactlyInAnyOrder("MERCADO_PAGO", "EFECTIVO");
        assertThat(contar("SELECT count(*) FROM pedido WHERE fecha < ? AND estado NOT IN ('RETIRADO', 'CANCELADO')", hoy))
                .as("los días pasados quedaron cerrados").isZero();
        assertThat(contar("SELECT count(*) FROM pedido WHERE fecha = ? AND estado IN "
                + "('TOMADO', 'EN_PREPARACION', 'PARA_RETIRAR')", hoy)).isGreaterThanOrEqualTo(3);
        // Frozen prices: by unit = the lines; the total adds the combos plus the units outside them.
        assertThat(contar("SELECT count(*) FROM pedido p WHERE total_por_unidad_centavos <> (SELECT sum((l.horno + "
                + "l.frita) * l.precio_unidad_centavos) FROM pedido_linea l WHERE l.pedido_id = p.id)")).isZero();
        assertThat(contar("SELECT count(*) FROM pedido p WHERE NOT EXISTS (SELECT 1 FROM pedido_combo c "
                + "WHERE c.pedido_id = p.id) AND total_centavos <> total_por_unidad_centavos")).isZero();
        assertThat(contar("SELECT count(*) FROM pedido p WHERE EXISTS (SELECT 1 FROM pedido_combo c "
                + "WHERE c.pedido_id = p.id) AND total_centavos >= total_por_unidad_centavos")).isZero();
        assertThat(contar("SELECT count(*) FROM pedido_combo")).isGreaterThan(0);
        assertThat(contar("SELECT count(*) FROM pedido p WHERE p.numero_del_dia > "
                + "(SELECT n.ultimo FROM pedido_numero_dia n WHERE n.fecha = p.fecha)")).isZero();

        // One cash close per past day, matching what its paid orders add up to.
        assertThat(contar("SELECT count(*) FROM cierre_caja")).isEqualTo(dias.size());
        assertThat(contar("SELECT count(*) FROM cierre_caja c WHERE esperado_mp <> coalesce((SELECT sum(total_centavos) "
                + "FROM pedido p WHERE p.fecha = c.fecha AND p.medio_pago = 'MERCADO_PAGO'), 0) OR esperado_efectivo <> "
                + "coalesce((SELECT sum(total_centavos) FROM pedido p WHERE p.fecha = c.fecha "
                + "AND p.medio_pago = 'EFECTIVO'), 0)")).isZero();

        // Stock moved the way the app moves it.
        assertThat(jdbc.queryForList("SELECT DISTINCT origen FROM movimiento_stock", String.class))
                .contains("COMPRA", "ANULACION_COMPRA", "CORRECCION_COMPRA", "EGRESO_MANUAL", "PRODUCCION",
                        "CONSUMO_PRODUCCION", "PEDIDO", "CANCELACION_PEDIDO");
    }

    @Test
    void el_libro_de_stock_cuadra_con_los_saldos() {
        // Every item's movements add up to its balance, and the last one records that balance.
        assertThat(contar("SELECT count(*) FROM saldo_stock s WHERE s.cantidad <> (SELECT sum(m.cantidad) FROM "
                + "movimiento_stock m WHERE m.tipo_item = s.tipo_item AND m.item_id = s.item_id)")).isZero();
        assertThat(contar("SELECT count(*) FROM saldo_stock s WHERE s.cantidad <> (SELECT m.saldo FROM movimiento_stock m "
                + "WHERE m.tipo_item = s.tipo_item AND m.item_id = s.item_id ORDER BY m.id DESC LIMIT 1)")).isZero();
        // Ledger order (id) is time order.
        assertThat(contar("SELECT count(*) FROM movimiento_stock a JOIN movimiento_stock b ON b.id = a.id + 1 "
                + "WHERE b.registrado_en < a.registrado_en")).isZero();
        // Each printed order took its empanadas once; every movement of an order points to it.
        assertThat(contar("SELECT count(*) FROM pedido p WHERE p.impreso_en IS NOT NULL AND NOT EXISTS "
                + "(SELECT 1 FROM movimiento_stock m WHERE m.pedido_id = p.id AND m.origen = 'PEDIDO')")).isZero();
        assertThat(contar("SELECT count(*) FROM pedido p WHERE p.impreso_en IS NULL AND EXISTS "
                + "(SELECT 1 FROM movimiento_stock m WHERE m.pedido_id = p.id)")).isZero();
    }

    @Test
    void una_segunda_vez_lista_no_carga_nada_de_nuevo() {
        Map<String, Long> antes = conteos();

        listo();
        listo();

        assertThat(conteos()).isEqualTo(antes);
    }

    @Test
    void sin_marca_pero_con_datos_del_negocio_no_mezcla_datos_ficticios() {
        Map<String, Object> marca = jdbc.queryForMap("SELECT * FROM configuracion WHERE clave = 'demo.datos_cargados'");
        jdbc.update("DELETE FROM configuracion WHERE clave = 'demo.datos_cargados'");
        try {
            Map<String, Long> antes = conteos();

            listo();

            assertThat(conteos()).isEqualTo(antes);
        } finally {
            jdbc.update("INSERT INTO configuracion (clave, valor, actualizado_en) VALUES (?, ?::jsonb, ?) "
                    + "ON CONFLICT DO NOTHING", marca.get("clave"), marca.get("valor").toString(), marca.get("actualizado_en"));
        }
    }

    @Test
    void sin_marca_pero_con_datos_del_negocio_no_crea_los_usuarios_demo() {
        // A shop database with the profile turned on by mistake must not get the public demo accounts.
        Map<String, Object> marca = jdbc.queryForMap("SELECT * FROM configuracion WHERE clave = 'demo.datos_cargados'");
        jdbc.update("DELETE FROM configuracion WHERE clave = 'demo.datos_cargados'");
        try {
            CuentasDemo cuentas = org.mockito.Mockito.mock(CuentasDemo.class);
            CargaDemo carga = new CargaDemo(cuentas, jdbc, new TransactionTemplate(transacciones), Clock.systemUTC());

            assertThat(carga.cargar()).isEqualTo(CargaDemo.Resultado.HABIA_DATOS);

            org.mockito.Mockito.verify(cuentas, org.mockito.Mockito.never()).asegurar();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM configuracion WHERE clave = 'demo.datos_cargados'",
                    Long.class)).isZero();
        } finally {
            jdbc.update("INSERT INTO configuracion (clave, valor, actualizado_en) VALUES (?, ?::jsonb, ?) "
                    + "ON CONFLICT DO NOTHING", marca.get("clave"), marca.get("valor").toString(), marca.get("actualizado_en"));
        }
    }

    @Test
    void el_panel_del_duenio_lee_los_datos_demo() throws Exception {
        ClienteDemo cliente = new ClienteDemo(mvc);
        Cookie duenio = cliente.login(ClienteDemo.DUENIO, ClienteDemo.PASSWORD);
        LocalDate cerrado = jdbc.queryForObject("SELECT max(fecha) FROM cierre_caja", LocalDate.class);

        mvc.perform(get("/api/insumos").cookie(duenio)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(greaterThan(14))));
        mvc.perform(get("/api/compras").cookie(duenio)).andExpect(status().isOk()).andExpect(jsonPath("$.total", greaterThan(19)));
        mvc.perform(get("/api/productos").cookie(duenio)).andExpect(status().isOk());
        mvc.perform(get("/api/catalogo/margenes").cookie(duenio)).andExpect(status().isOk());
        mvc.perform(get("/api/finanzas/resumen").cookie(duenio)).andExpect(status().isOk());
        mvc.perform(get("/api/finanzas/equilibrio").cookie(duenio)).andExpect(status().isOk());
        mvc.perform(get("/api/stock/saldos?tipo=PRODUCTO").cookie(duenio)).andExpect(status().isOk());
        mvc.perform(get("/api/stock/movimientos?tipo=INSUMO").cookie(duenio)).andExpect(status().isOk());
        mvc.perform(get("/api/pedidos/configuracion").cookie(duenio)).andExpect(status().isOk());
        mvc.perform(get("/api/pedidos/cierre?fecha=" + cerrado).cookie(duenio)).andExpect(status().isOk())
                .andExpect(jsonPath("$.cierre").exists());
        mvc.perform(get("/api/pedidos").cookie(duenio)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(2))));
        mvc.perform(get("/api/pedidos/toma").cookie(duenio)).andExpect(status().isOk());
    }

    /** What a restart does: the app is ready again. */
    private void listo() {
        context.publishEvent(new ApplicationReadyEvent(new SpringApplication(), new String[0], context, Duration.ZERO));
    }

    private Map<String, Long> conteos() {
        Map<String, Long> conteos = new LinkedHashMap<>();
        TABLAS.forEach(t -> conteos.put(t, contar("SELECT count(*) FROM " + t)));
        return conteos;
    }

    private long contar(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    /** Per gram of "Carne picada": its first or last valid purchase. */
    private BigDecimal costoUnitario(String orden) {
        return jdbc.queryForObject("SELECT round(i.costo_centavos / i.cantidad, 6) FROM compra_item i JOIN compra c "
                + "ON c.id = i.compra_id JOIN insumo s ON s.id = i.insumo_id WHERE s.nombre = 'Carne picada' AND NOT c.anulada "
                + "ORDER BY c.fecha " + orden + ", c.id " + orden + " LIMIT 1", BigDecimal.class);
    }
}
