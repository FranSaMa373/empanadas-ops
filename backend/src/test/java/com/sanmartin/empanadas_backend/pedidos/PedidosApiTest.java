package com.sanmartin.empanadas_backend.pedidos;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Orders: S3, S4, S6, S9, S12, D1–D3, D5 (the week's opening hours, S15, are in JornadaApiTest). The clock stands at 20:02 of 20/11/2026 (Buenos Aires). */
class PedidosApiTest extends PedidosApiSoporte {

    // ---------- security (D5) ----------

    @Test
    void anonimo_recibe_401() throws Exception {
        mvc.perform(get(PEDIDOS)).andExpect(status().isUnauthorized());
        mvc.perform(get(PEDIDOS + "/toma")).andExpect(status().isUnauthorized());
        mvc.perform(get(PEDIDOS + "/cola-impresion")).andExpect(status().isUnauthorized());
        mvc.perform(post(PEDIDOS).with(csrf()).with(nuevaClave()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"lineas\":[]}")).andExpect(status().isUnauthorized());
        assertThat(pedidosGuardados()).isZero();
    }

    @Test
    void empleado_toma_imprime_cobra_y_retira_pero_no_configura_horarios_ni_cierra_caja() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");

        consultar(empleado, PEDIDOS + "/toma").andExpect(status().isOk());
        long id = leer(crearPedido(empleado, "20:30", "María", null, linea(carne, 1, 0))
                .andExpect(status().isCreated()), "$.id");
        accion(empleado, id, "impreso").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
        accion(empleado, id, "listo").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("PARA_RETIRAR"));
        cobrar(empleado, id, "EFECTIVO").andExpect(status().isOk()).andExpect(jsonPath("$.pago").value("PAGADO"));
        accion(empleado, id, "retirado").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("RETIRADO"));
        consultar(empleado, PEDIDOS).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        consultar(empleado, PEDIDOS + "/cola-impresion").andExpect(status().isOk());

        consultar(empleado, PEDIDOS + "/configuracion").andExpect(status().isForbidden());
        enviar(empleado, put(PEDIDOS + "/configuracion"), "{\"dias\":[]}")
                .andExpect(status().isForbidden());
        consultar(empleado, PEDIDOS + "/cierre").andExpect(status().isForbidden());
        enviar(empleado, post(PEDIDOS + "/cierre"), "{\"contadoMp\":0,\"contadoEfectivo\":0}")
                .andExpect(status().isForbidden());
        assertThat(intervalosGuardados()).as("the week V20 seeds, untouched").isEqualTo(7);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cierre_caja", Long.class)).isZero();
    }

    // ---------- order screen data (S1, P1) ----------

    @Test
    void la_toma_trae_hora_horarios_desde_el_siguiente_numero_y_productos_de_la_comanda() throws Exception {
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");

        consultar(empleado, PEDIDOS + "/toma")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fecha").value("2026-11-20"))
                .andExpect(jsonPath("$.ahora").value("20:02"))
                .andExpect(jsonPath("$.jornada[0].desde").value("19:00"))
                .andExpect(jsonPath("$.jornada[0].hasta").value("23:00"))
                .andExpect(jsonPath("$.horarios", hasSize(36)))
                .andExpect(jsonPath("$.horarios[0]").value("20:05"))
                .andExpect(jsonPath("$.horarios[35]").value("23:00"))
                .andExpect(jsonPath("$.proximoNumero").value(1))
                .andExpect(jsonPath("$.productos[*].id", contains((int) carne, (int) pollo)))
                .andExpect(jsonPath("$.productos[0].nombreCorto").value("Carne"))
                .andExpect(jsonPath("$.productos[1].orden").value(2));
    }

    @Test
    void los_horarios_de_la_toma_van_cada_5_minutos_despues_de_ahora_hasta_el_cierre() throws Exception {
        consultar(empleado, PEDIDOS + "/toma")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ahora").value("20:02"))
                .andExpect(jsonPath("$.horarios", hasSize(36)))
                .andExpect(jsonPath("$.horarios[0]").value("20:05"))
                .andExpect(jsonPath("$.horarios[1]").value("20:10"))
                .andExpect(jsonPath("$.horarios[2]").value("20:15"))
                .andExpect(jsonPath("$.horarios[34]").value("22:55"))
                .andExpect(jsonPath("$.horarios[35]").value("23:00"));
    }

    @Test
    void retirar_a_las_20_05_se_toma_y_a_las_20_07_da_400_sin_guardar_nada() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");

        crearPedido(empleado, "20:07", null, null, linea(carne, 1, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La hora de retiro tiene que ser cada 5 minutos (por ejemplo 20:05)"));
        assertThat(pedidosGuardados()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pedido_numero_dia", Long.class)).isZero();

        crearPedido(empleado, "20:05", null, null, linea(carne, 1, 0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.retiraA").value("20:05"));
        consultar(empleado, PEDIDOS)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].retiraA").value("20:05"));
    }

    @Test
    void la_toma_le_muestra_al_empleado_el_stock_de_cada_producto_y_0_si_nunca_se_movio() throws Exception {
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        definirReceta(carne, ing(tapas, "1"));
        cargarStock("productos", carne, "24");

        consultar(empleado, PEDIDOS + "/toma")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[*].id", contains((int) carne, (int) pollo)))
                .andExpect(jsonPath("$.productos[0].stock").value(24.0))
                .andExpect(jsonPath("$.productos[1].stock").value(0));
    }

    // ---------- taking an order (S9, S12, D3) ----------

    @Test
    void con_combos_24_comunes_son_dos_docenas_y_queda_tomado_para_imprimir() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long docena = crearCombo("Docena", 12, 2_400_000L, comunId());
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");

        long id = leer(crearPedido(empleado, "20:30", "  María ", null, linea(carne, 10, 4), linea(pollo, 0, 10))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.fecha").value("2026-11-20"))
                .andExpect(jsonPath("$.canal").value("MANUAL"))
                .andExpect(jsonPath("$.retiraA").value("20:30"))
                .andExpect(jsonPath("$.mostrador").value(false))
                .andExpect(jsonPath("$.horaPedido").value("20:02"))
                .andExpect(jsonPath("$.nombre").value("María"))
                .andExpect(jsonPath("$.telefono").value(nullValue()))
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.pago").value("SIN_PAGAR"))
                .andExpect(jsonPath("$.medioPago").value(nullValue()))
                .andExpect(jsonPath("$.usarCombos").value(true))
                .andExpect(jsonPath("$.total").value(4_800_000L))
                .andExpect(jsonPath("$.totalPorUnidad").value(24 * PRECIO_UNIDAD))
                .andExpect(jsonPath("$.ahorro").value(24 * PRECIO_UNIDAD - 4_800_000L))
                .andExpect(jsonPath("$.combos", hasSize(1)))
                .andExpect(jsonPath("$.combos[0].comboId").value(docena))
                .andExpect(jsonPath("$.combos[0].nombre").value("Docena"))
                .andExpect(jsonPath("$.combos[0].cantidad").value(12))
                .andExpect(jsonPath("$.combos[0].precio").value(2_400_000L))
                .andExpect(jsonPath("$.combos[0].veces").value(2))
                .andExpect(jsonPath("$.lineas[*].productoId", contains((int) carne, (int) pollo)))
                .andExpect(jsonPath("$.lineas[0].nombre").value("Carne"))
                .andExpect(jsonPath("$.lineas[0].nombreCorto").value("Carne"))
                .andExpect(jsonPath("$.lineas[0].horno").value(10))
                .andExpect(jsonPath("$.lineas[0].frita").value(4))
                .andExpect(jsonPath("$.lineas[0].precioUnidad").value(PRECIO_UNIDAD))
                .andExpect(jsonPath("$.cantidadEmpanadas").value(24))
                .andExpect(jsonPath("$.horno").value(10))
                .andExpect(jsonPath("$.fritas").value(14))
                .andExpect(jsonPath("$.avisosStock", contains(
                        "Carne no tiene receta: se sumaron 14 para el pedido sin descontar insumos",
                        "Pollo no tiene receta: se sumaron 10 para el pedido sin descontar insumos")))
                .andExpect(jsonPath("$.impresoEn").value(nullValue())), "$.id");

        consultar(empleado, PEDIDOS + "/cola-impresion")
                .andExpect(jsonPath("$[*].pedido.id", contains((int) id)));
        assertThat(movimientos()).as("taking an order takes its stock: produced and taken, per product").isEqualTo(4);
    }

    /** Ajustes S12: only the combos of the order's business day (Buenos Aires) apply, without a warning. */
    @Test
    void el_pedido_usa_solo_los_combos_de_su_dia_de_negocio() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long viernes = leer(enviar(post("/api/catalogo/combos"),
                "{\"nombre\":\"Docena viernes\",\"cantidad\":12,\"precio\":2000000,\"tarifaIds\":[%d],\"dias\":[\"FRIDAY\"]}"
                        .formatted(comunId())).andExpect(status().isCreated()), "$.id");
        long sabado = leer(enviar(post("/api/catalogo/combos"),
                "{\"nombre\":\"Docena sábado\",\"cantidad\":12,\"precio\":1800000,\"tarifaIds\":[%d],\"dias\":[\"SATURDAY\"]}"
                        .formatted(comunId())).andExpect(status().isCreated()), "$.id");
        long carne = crearProducto("Carne");

        // Friday 22:30 in Buenos Aires is already Saturday in UTC: the business day is still Friday.
        reloj.poner(LocalDateTime.of(2026, 11, 20, 22, 30));
        enviar(empleado, post(PEDIDOS + "/cotizacion"), "{\"lineas\":[%s],\"usarCombos\":true}".formatted(linea(carne, 12, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2_000_000L))
                .andExpect(jsonPath("$.combos[*].comboId", contains((int) viernes)));
        crearPedido(empleado, null, null, null, linea(carne, 12, 0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value("2026-11-20"))
                .andExpect(jsonPath("$.total").value(2_000_000L))
                .andExpect(jsonPath("$.combos[*].comboId", contains((int) viernes)));

        reloj.poner(LocalDateTime.of(2026, 11, 21, 20, 2));
        crearPedido(empleado, null, null, null, linea(carne, 12, 0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value("2026-11-21"))
                .andExpect(jsonPath("$.total").value(1_800_000L))
                .andExpect(jsonPath("$.combos[*].comboId", contains((int) sabado)));

        // Sunday: neither applies, by unit and no warning.
        reloj.poner(LocalDateTime.of(2026, 11, 22, 20, 2));
        crearPedido(empleado, null, null, null, linea(carne, 12, 0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(12 * PRECIO_UNIDAD))
                .andExpect(jsonPath("$.combos", empty()))
                .andExpect(jsonPath("$.avisosStock", contains(
                        "Carne no tiene receta: se sumaron 12 para el pedido sin descontar insumos")));
    }

    @Test
    void quitar_combo_cobra_todo_por_unidad() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        crearCombo("Docena", 12, 2_400_000L, comunId());
        long carne = crearProducto("Carne");

        crearPedido(duenio, null, null, false, linea(carne, 24, 0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usarCombos").value(false))
                .andExpect(jsonPath("$.mostrador").value(true))
                .andExpect(jsonPath("$.retiraA").value(nullValue()))
                .andExpect(jsonPath("$.total").value(24 * PRECIO_UNIDAD))
                .andExpect(jsonPath("$.ahorro").value(0))
                .andExpect(jsonPath("$.combos", empty()));
    }

    @Test
    void la_cotizacion_muestra_el_ahorro_sin_crear_nada() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        crearCombo("Docena", 12, 2_400_000L, comunId());
        long carne = crearProducto("Carne");

        enviar(empleado, post(PEDIDOS + "/cotizacion"),
                "{\"lineas\":[%s,%s],\"usarCombos\":true}".formatted(linea(carne, 6, 0), linea(carne, 0, 7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2_400_000L + PRECIO_UNIDAD))
                .andExpect(jsonPath("$.totalPorUnidad").value(13 * PRECIO_UNIDAD))
                .andExpect(jsonPath("$.ahorro").value(12 * PRECIO_UNIDAD - 2_400_000L))
                .andExpect(jsonPath("$.combos[0].nombre").value("Docena"))
                .andExpect(jsonPath("$.combos[0].veces").value(1))
                .andExpect(jsonPath("$.cantidadEmpanadas").value(13))
                .andExpect(jsonPath("$.horno").value(6))
                .andExpect(jsonPath("$.fritas").value(7))
                .andExpect(jsonPath("$.limiteSuperado").value(false));
        enviar(empleado, post(PEDIDOS + "/cotizacion"), "{\"lineas\":[],\"usarCombos\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.combos", empty()))
                .andExpect(jsonPath("$.cantidadEmpanadas").value(0));

        assertThat(pedidosGuardados()).isZero();
        consultar(PEDIDOS + "/toma").andExpect(jsonPath("$.proximoNumero").value(1));
    }

    @Test
    void los_precios_quedan_congelados_aunque_cambie_el_catalogo() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long id = pedido("21:00", null, linea(carne, 2, 1));

        preciarComun(300_000L);

        consultar(PEDIDOS + "/{id}", id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3 * PRECIO_UNIDAD))
                .andExpect(jsonPath("$.lineas[0].precioUnidad").value(PRECIO_UNIDAD));
    }

    @Test
    void datos_invalidos_no_guardan_nada_ni_gastan_numero() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long vieja = crearProducto("Vieja");
        desactivarProducto(vieja);

        crearPedido(duenio, "20:00", null, null, linea(carne, 1, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La hora de retiro ya pasó: elegí una después de las 20:02"));
        crearPedido(duenio, "23:15", null, null, linea(carne, 1, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A esa hora no se toman pedidos: hoy se atiende de 19:00 a 23:00"));
        crearPedido(duenio, "20:22", null, null, linea(carne, 1, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La hora de retiro tiene que ser cada 5 minutos (por ejemplo 20:05)"));
        crearPedido(duenio, null, null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El pedido no tiene empanadas"));
        crearPedido(duenio, null, null, null, linea(carne, 0, 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El pedido no tiene empanadas"));
        crearPedido(duenio, null, null, null, linea(carne, -1, 2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Las cantidades no pueden ser negativas"));
        crearPedido(duenio, null, null, null, linea(vieja, 1, 0))
                .andExpect(status().isConflict());

        assertThat(pedidosGuardados()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pedido_numero_dia", Long.class)).isZero();
        crearPedido(duenio, null, null, null, linea(carne, 1, 0)).andExpect(jsonPath("$.numero").value(1));
    }

    @Test
    void un_producto_repetido_en_la_pantalla_se_suma_en_una_linea() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");

        crearPedido(duenio, null, null, null, linea(carne, 2, 0), linea(carne, 1, 3))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineas", hasSize(1)))
                .andExpect(jsonPath("$.lineas[0].horno").value(3))
                .andExpect(jsonPath("$.lineas[0].frita").value(3))
                .andExpect(jsonPath("$.total").value(6 * PRECIO_UNIDAD));
    }

    // ---------- number of the day (S9, D1) ----------

    @Test
    void el_numero_del_dia_sigue_y_vuelve_a_1_al_dia_siguiente() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");

        crearPedido(duenio, null, null, null, linea(carne, 1, 0)).andExpect(jsonPath("$.numero").value(1));
        crearPedido(duenio, null, null, null, linea(carne, 1, 0)).andExpect(jsonPath("$.numero").value(2));
        consultar(PEDIDOS + "/toma").andExpect(jsonPath("$.proximoNumero").value(3));

        reloj.poner(LocalDateTime.of(2026, 11, 21, 19, 30));
        crearPedido(duenio, null, null, null, linea(carne, 1, 0))
                .andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.fecha").value("2026-11-21"));
        consultar(PEDIDOS).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void pedidos_simultaneos_reciben_numeros_distintos_y_seguidos() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        int cantidad = 8;
        ExecutorService pool = Executors.newFixedThreadPool(cantidad);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Long>> numeros = new ArrayList<>();
            for (int i = 0; i < cantidad; i++) {
                Callable<Long> tomar = () -> {
                    largada.await();
                    ResultActions r = crearPedido(empleado, null, null, null, linea(carne, 1, 0));
                    r.andExpect(status().isCreated());
                    return leer(r, "$.numero");
                };
                numeros.add(pool.submit(tomar));
            }
            largada.countDown();
            List<Long> obtenidos = new ArrayList<>();
            for (Future<Long> f : numeros) {
                obtenidos.add(f.get(60, TimeUnit.SECONDS));
            }
            assertThat(obtenidos).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT numero_del_dia) FROM pedido", Long.class)).isEqualTo(8L);
    }

    // ---------- print queue and stock (S3, S6) ----------

    @Test
    void la_cola_trae_los_tomados_del_mas_viejo_al_mas_nuevo_con_la_grilla_completa() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long pollo = crearProducto("Pollo");
        long humita = crearProducto("Humita");
        long primero = pedido("21:00", "Juan", linea(humita, 0, 2), linea(carne, 3, 0));
        long segundo = pedido(null, null, linea(pollo, 1, 1));
        long impreso = pedido(null, null, linea(pollo, 1, 0));
        accion(impreso, "impreso").andExpect(status().isOk());

        consultar(empleado, PEDIDOS + "/cola-impresion")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].pedido.id", contains((int) primero, (int) segundo)))
                .andExpect(jsonPath("$[0].pedido.numero").value(1))
                .andExpect(jsonPath("$[0].pedido.nombre").value("Juan"))
                .andExpect(jsonPath("$[0].pedido.retiraA").value("21:00"))
                .andExpect(jsonPath("$[0].grilla[*].productoId", contains((int) carne, (int) pollo, (int) humita)))
                .andExpect(jsonPath("$[0].grilla[*].nombreCorto", contains("Carne", "Pollo", "Humita")))
                .andExpect(jsonPath("$[0].grilla[*].horno", contains(3, 0, 0)))
                .andExpect(jsonPath("$[0].grilla[*].frita", contains(0, 0, 2)));

        consultar(empleado, PEDIDOS + "/{id}/comanda", impreso)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedido.estado").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.grilla[*].horno", contains(0, 1, 0)));
    }

    @Test
    void tomar_con_stock_descuenta_al_tomarlo_e_imprimir_no_mueve_nada() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long carne = crearProducto("Carne");
        definirReceta(carne, ing(tapas, "1"));
        cargarStock("productos", carne, "10");
        long antes = movimientos();

        long id = leer(crearPedido(empleado, null, null, null, linea(carne, 3, 1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.avisosStock", empty())), "$.id");
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(6.0));
        assertThat(movimientos()).as("only the PEDIDO egress").isEqualTo(antes + 1);
        assertThat(jdbc.queryForObject("SELECT origen FROM movimiento_stock WHERE pedido_id = ?", String.class, id))
                .isEqualTo("PEDIDO");
        long tomado = movimientos();

        accion(empleado, id, "impreso").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.avisosStock", empty()));
        accion(empleado, id, "impreso").andExpect(status().isOk());
        accion(empleado, id, "listo").andExpect(status().isOk());
        accion(empleado, id, "retirado").andExpect(status().isOk());
        assertThat(movimientos()).as("printing, reprinting and moving states move nothing").isEqualTo(tomado);
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(6.0));
    }

    @Test
    void tomar_produce_el_faltante_al_tomarlo_y_imprimir_o_reimprimir_no_mueve_mas() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long queso = crearInsumo("Queso", "GRAMO");
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStock("insumos", queso, "100");
        long carne = crearProducto("Carne");
        definirReceta(carne, ing(queso, "100"), ing(tapas, "1"));
        cargarStock("productos", carne, "2");
        long antes = movimientos();

        long id = leer(crearPedido(duenio, "20:30", "María", null, linea(carne, 3, 2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.impresoEn").value(nullValue()))
                .andExpect(jsonPath("$.avisosStock", contains(
                        "Carne: se produjeron 3 para el pedido y se agregaron insumos sin precio (nunca se compraron): "
                                + "Queso 200 g; Tapas 3 u"))), "$.id");
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(0.0));
        // PRODUCCION_PEDIDO + PEDIDO on Carne; per supply AGREGADO_PEDIDO + CONSUMO_PRODUCCION.
        assertThat(movimientos()).isEqualTo(antes + 6);
        assertThat(jdbc.queryForList("SELECT saldo FROM movimiento_stock WHERE origen = 'CONSUMO_PRODUCCION'",
                java.math.BigDecimal.class)).allSatisfy(s -> assertThat(s).isEqualByComparingTo("0"));
        long despues = movimientos();

        accion(empleado, id, "impreso")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.impresoEn").value(not(nullValue())))
                .andExpect(jsonPath("$.avisosStock", hasSize(1)));
        accion(empleado, id, "impreso")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.avisosStock", hasSize(1)));
        assertThat(movimientos()).as("printing and reprinting move nothing").isEqualTo(despues);
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(0.0));
        consultar(PEDIDOS + "/cola-impresion").andExpect(jsonPath("$", empty()));
        consultar(PEDIDOS + "/{id}", id).andExpect(jsonPath("$.avisosStock", hasSize(1)));
    }

    @Test
    void un_pedido_tomado_antes_del_cambio_descuenta_una_vez_al_imprimirlo() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long carne = crearProducto("Carne");
        definirReceta(carne, ing(tapas, "1"));
        long id = pedido(null, null, linea(carne, 4, 0));
        // As if it had been taken before stock moved at creation: no movement points to it.
        jdbc.update("DELETE FROM movimiento_stock");
        jdbc.update("DELETE FROM saldo_stock");
        cargarStock("productos", carne, "10");
        long antes = movimientos();

        accion(id, "impreso").andExpect(status().isOk()).andExpect(jsonPath("$.avisosStock", empty()));
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(6.0));
        assertThat(movimientos()).isEqualTo(antes + 1);

        accion(id, "impreso").andExpect(status().isOk());
        assertThat(movimientos()).as("a reprint does not discount again").isEqualTo(antes + 1);
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(6.0));
    }

    @Test
    void cancelar_devuelve_una_vez_las_empanadas_impreso_o_no_y_la_produccion_queda() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long tapas = crearInsumo("Tapas", "UNIDAD");
        cargarStock("insumos", tapas, "100");
        long carne = crearProducto("Carne");
        definirReceta(carne, ing(tapas, "1"));
        cargarStock("productos", carne, "10");
        long impreso = pedido(null, null, linea(carne, 4, 0));
        accion(impreso, "impreso").andExpect(status().isOk()).andExpect(jsonPath("$.avisosStock", empty()));
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(6.0));

        accion(empleado, impreso, "cancelar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"))
                .andExpect(jsonPath("$.canceladoEn").value(not(nullValue())));
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(10.0));

        // Not printed, but discounted when taken: cancelling gives it back, once.
        long tomado = pedido(null, null, linea(carne, 2, 0));
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(8.0));
        long antes = movimientos();
        accion(tomado, "cancelar").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADO"));
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(10.0));
        assertThat(movimientos()).as("one CANCELACION_PEDIDO").isEqualTo(antes + 1);
        accion(tomado, "cancelar").andExpect(status().isConflict());
        accion(tomado, "impreso").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 2 está cancelado"));
        assertThat(movimientos()).isEqualTo(antes + 1);
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(10.0));

        // A shortfall produced when taking stays after cancelling: only what the order took comes back.
        long grande = pedido(null, null, linea(carne, 12, 0));
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(0.0));
        accion(grande, "cancelar").andExpect(status().isOk());
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(12.0));
        assertThat(jdbc.queryForObject("SELECT cantidad FROM saldo_stock WHERE tipo_item = 'INSUMO' AND item_id = ?",
                java.math.BigDecimal.class, tapas)).isEqualByComparingTo("98");
    }

    // ---------- states and payment (S4) ----------

    @Test
    void cobrar_es_aparte_de_la_preparacion_y_un_cobrado_no_se_cancela() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long id = pedido(null, null, linea(carne, 1, 0));

        cobrar(empleado, id, "MERCADO_PAGO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.pago").value("PAGADO"))
                .andExpect(jsonPath("$.medioPago").value("MERCADO_PAGO"))
                .andExpect(jsonPath("$.cobradoEn").value(not(nullValue())));
        cobrar(empleado, id, "EFECTIVO").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 ya está cobrado"));
        accion(id, "cancelar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 está cobrado: primero anulá el cobro"));
        cobrar(empleado, id, "BITCOIN").andExpect(status().isBadRequest());
        enviar(empleado, post(PEDIDOS + "/{id}/cobrar", id), "{}").andExpect(status().isBadRequest());

        accion(empleado, id, "anular-cobro")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pago").value("SIN_PAGAR"))
                .andExpect(jsonPath("$.medioPago").value(nullValue()));
        accion(id, "cancelar").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADO"));
    }

    @Test
    void transiciones_prohibidas_dan_409_y_no_cambian_nada() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long id = pedido(null, null, linea(carne, 1, 0));

        accion(id, "listo").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 todavía no se imprimió"));
        accion(id, "retirado").andExpect(status().isConflict());
        consultar(PEDIDOS + "/{id}", id).andExpect(jsonPath("$.estado").value("TOMADO"));

        accion(id, "impreso").andExpect(status().isOk());
        accion(id, "listo").andExpect(status().isOk());
        accion(id, "retirado").andExpect(status().isOk()).andExpect(jsonPath("$.retiradoEn").value(not(nullValue())));
        accion(id, "listo").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 ya fue retirado"));
        accion(id, "cancelar").andExpect(status().isConflict());
        consultar(PEDIDOS + "/{id}", id).andExpect(jsonPath("$.estado").value("RETIRADO"));

        accion(999_999L, "listo").andExpect(status().isNotFound());
    }

    /** S13 (c), L16: Retirado only from Para retirar. */
    @Test
    void retirado_desde_en_preparacion_da_409_y_no_cambia_nada() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long id = pedido(null, null, linea(carne, 1, 0));
        accion(empleado, id, "impreso").andExpect(status().isOk());

        accion(empleado, id, "retirado").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Primero pasá el pedido N° 1 a Para retirar"));
        consultar(PEDIDOS + "/{id}", id)
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.retiradoEn").value(nullValue()));

        accion(empleado, id, "listo").andExpect(status().isOk());
        accion(empleado, id, "retirado").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RETIRADO"));
    }

    // ---------- backward moves and the no-print forward move (S2) ----------

    @Test
    void empleado_vuelve_un_paso_atras_hasta_pendiente_sin_mover_stock_ni_reimprimir_solo() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long carne = crearProducto("Carne");
        definirReceta(carne, ing(tapas, "1"));
        cargarStock("productos", carne, "10");
        long id = pedido(null, null, linea(carne, 3, 0));
        String impresoEn = texto(accion(empleado, id, "impreso").andExpect(status().isOk()), "$.impresoEn");
        accion(empleado, id, "listo").andExpect(status().isOk());
        long antes = movimientos();

        accion(empleado, id, "volver")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.impresoEn").value(impresoEn));
        accion(empleado, id, "volver")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.impresoEn").value(impresoEn));
        accion(empleado, id, "volver").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 ya está pendiente"));
        consultar(PEDIDOS + "/{id}", id).andExpect(jsonPath("$.estado").value("TOMADO"));

        consultar(empleado, PEDIDOS + "/cola-impresion")
                .andExpect(jsonPath("$", empty()));
        assertThat(movimientos()).as("going back moves no stock").isEqualTo(antes);
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(7.0));
    }

    @Test
    void preparar_sin_imprimir_solo_si_ya_se_imprimio_y_reimprimir_no_mueve_nada() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long tapas = crearInsumo("Tapas", "UNIDAD");
        long carne = crearProducto("Carne");
        definirReceta(carne, ing(tapas, "1"));
        cargarStock("productos", carne, "10");
        long id = pedido(null, null, linea(carne, 3, 0));
        long antes = movimientos();

        accion(empleado, id, "preparar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 todavía no se imprimió: imprimilo para prepararlo"));
        consultar(PEDIDOS + "/{id}", id)
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.impresoEn").value(nullValue()));

        String impresoEn = texto(accion(empleado, id, "impreso").andExpect(status().isOk()), "$.impresoEn");
        accion(empleado, id, "preparar").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 ya está en preparación"));
        accion(empleado, id, "volver").andExpect(status().isOk());

        // A reprint from Pendiente never moves it nor the stock.
        accion(empleado, id, "impreso")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.impresoEn").value(impresoEn));
        accion(empleado, id, "listo").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El pedido N° 1 está pendiente: primero pasalo a En preparación"));

        accion(empleado, id, "preparar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"))
                .andExpect(jsonPath("$.impresoEn").value(impresoEn));
        accion(empleado, id, "listo").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("PARA_RETIRAR"));
        assertThat(movimientos()).as("preparar, volver and reprinting move no stock").isEqualTo(antes);
        saldoProducto(carne).andExpect(jsonPath("$[0].cantidad").value(7.0));
    }

    @Test
    void volver_o_preparar_desde_entregado_o_cancelado_da_409_y_no_cambia_nada() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long retirado = pedido(null, null, linea(carne, 1, 0));
        accion(retirado, "impreso").andExpect(status().isOk());
        accion(retirado, "listo").andExpect(status().isOk());
        accion(retirado, "retirado").andExpect(status().isOk());
        long cancelado = pedido(null, null, linea(carne, 1, 0));
        accion(cancelado, "impreso").andExpect(status().isOk());
        accion(cancelado, "cancelar").andExpect(status().isOk());
        long antes = movimientos();

        for (String accion : List.of("volver", "preparar")) {
            accion(empleado, retirado, accion).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("El pedido N° 1 ya fue retirado"));
            accion(empleado, cancelado, accion).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("El pedido N° 2 está cancelado"));
        }
        consultar(PEDIDOS + "/{id}", retirado).andExpect(jsonPath("$.estado").value("RETIRADO"));
        consultar(PEDIDOS + "/{id}", cancelado).andExpect(jsonPath("$.estado").value("CANCELADO"));
        assertThat(movimientos()).isEqualTo(antes);
        accion(999_999L, "volver").andExpect(status().isNotFound());
        accion(999_999L, "preparar").andExpect(status().isNotFound());
    }

    @Test
    void volver_y_preparar_repetidos_con_la_misma_clave_se_aplican_una_vez() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long id = pedido(null, null, linea(carne, 1, 0));
        accion(id, "impreso").andExpect(status().isOk());
        accion(id, "listo").andExpect(status().isOk());

        UUID volver = UUID.randomUUID();
        accionConClave(id, "volver", volver).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
        accionConClave(id, "volver", volver).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
        consultar(PEDIDOS + "/{id}", id).andExpect(jsonPath("$.estado").value("EN_PREPARACION"));

        accion(id, "volver").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("TOMADO"));
        UUID preparar = UUID.randomUUID();
        accionConClave(id, "preparar", preparar).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
        accionConClave(id, "preparar", preparar).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
        consultar(PEDIDOS + "/{id}", id).andExpect(jsonPath("$.estado").value("EN_PREPARACION"));

        mvc.perform(post(PEDIDOS + "/{id}/volver", id).with(empleado).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Falta el encabezado Idempotency-Key"));
    }

    private ResultActions accionConClave(long pedidoId, String accion, UUID clave) throws Exception {
        return mvc.perform(post(PEDIDOS + "/{id}/" + accion, pedidoId).with(empleado).with(csrf())
                .header("Idempotency-Key", clave.toString()).contentType(MediaType.APPLICATION_JSON).content(""));
    }

    private static String texto(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    // ---------- tonight's orders (S5) ----------

    @Test
    void la_noche_muestra_primero_los_que_retiran_antes_y_al_final_retirados_y_cancelados() throws Exception {
        preciarComun(PRECIO_UNIDAD);
        long carne = crearProducto("Carne");
        long a2100 = pedido("21:00", "A", linea(carne, 1, 0));
        long mostrador2002 = pedido(null, "B", linea(carne, 1, 0));
        long a2015 = pedido("20:15", "C", linea(carne, 1, 0));
        long retirado = pedido("20:30", "D", linea(carne, 1, 0));
        long cancelado = pedido("20:45", "E", linea(carne, 1, 0));
        accion(retirado, "impreso").andExpect(status().isOk());
        accion(retirado, "listo").andExpect(status().isOk());
        accion(retirado, "retirado").andExpect(status().isOk());
        accion(cancelado, "cancelar").andExpect(status().isOk());
        reloj.poner(AHORA.withMinute(40));
        long mostrador2040 = pedido(null, "F", linea(carne, 1, 0));
        // another day does not show
        reloj.poner(AHORA.minusDays(1));
        pedido(null, "Ayer", linea(carne, 1, 0));
        reloj.poner(AHORA.withMinute(41));

        consultar(empleado, PEDIDOS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains((int) mostrador2002, (int) a2015, (int) mostrador2040,
                        (int) a2100, (int) retirado, (int) cancelado)))
                .andExpect(jsonPath("$[0].horaPedido").value("20:02"))
                .andExpect(jsonPath("$[2].horaPedido").value("20:40"))
                .andExpect(jsonPath("$[2].numero").value(6))
                .andExpect(jsonPath("$[0].lineas[0].nombreCorto").value("Carne"));
    }
}
