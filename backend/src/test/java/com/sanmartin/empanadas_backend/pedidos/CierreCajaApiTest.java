package com.sanmartin.empanadas_backend.pedidos;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** S7: what should be in Mercado Pago and in cash, what was counted, the difference. Owner only (D5). */
class CierreCajaApiTest extends PedidosApiSoporte {

    private static final String CIERRE = PEDIDOS + "/cierre";
    private static final long UNIDAD = 100_000L;

    private long carne;

    @BeforeEach
    void catalogo() throws Exception {
        preciarComun(UNIDAD);
        carne = crearProducto("Carne");
    }

    /** n empanadas of Carne for Mostrador. */
    private long pedidoDe(int empanadas, String nombre) throws Exception {
        return pedido(null, nombre, linea(carne, empanadas, 0));
    }

    @Test
    void lo_esperado_suma_los_cobrados_por_medio_y_avisa_los_sin_cobrar() throws Exception {
        long mp1 = pedidoDe(3, "MP uno");
        long mp2 = pedidoDe(2, "MP dos");
        long efectivo = pedidoDe(4, "Efectivo");
        long sinCobrarRetirado = pedidoDe(1, "Se fue sin pagar");
        long sinCobrarTomado = pedidoDe(5, "Todavía no vino");
        long cancelado = pedidoDe(7, "Error");
        cobrar(duenio, mp1, "MERCADO_PAGO").andExpect(status().isOk());
        cobrar(duenio, mp2, "MERCADO_PAGO").andExpect(status().isOk());
        cobrar(duenio, efectivo, "EFECTIVO").andExpect(status().isOk());
        accion(mp1, "impreso").andExpect(status().isOk());
        accion(mp1, "listo").andExpect(status().isOk());
        accion(mp1, "retirado").andExpect(status().isOk());
        accion(sinCobrarRetirado, "impreso").andExpect(status().isOk());
        accion(sinCobrarRetirado, "listo").andExpect(status().isOk());
        accion(sinCobrarRetirado, "retirado").andExpect(status().isOk());
        accion(cancelado, "cancelar").andExpect(status().isOk());

        consultar(CIERRE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fecha").value("2026-11-20"))
                .andExpect(jsonPath("$.esperadoMp").value(5 * UNIDAD))
                .andExpect(jsonPath("$.esperadoEfectivo").value(4 * UNIDAD))
                .andExpect(jsonPath("$.esperadoTotal").value(9 * UNIDAD))
                .andExpect(jsonPath("$.cantidadPedidos").value(5))
                .andExpect(jsonPath("$.porEstado[*].estado", contains("TOMADO", "EN_PREPARACION", "EN_CAMINO",
                        "PARA_RETIRAR", "RETIRADO", "CANCELADO")))
                .andExpect(jsonPath("$.porEstado[*].cantidad", contains(3, 0, 0, 0, 2, 1)))
                .andExpect(jsonPath("$.sinCobrar[*].id", contains((int) sinCobrarRetirado, (int) sinCobrarTomado)))
                .andExpect(jsonPath("$.sinCobrar[0].numero").value(4))
                .andExpect(jsonPath("$.sinCobrar[0].nombre").value("Se fue sin pagar"))
                .andExpect(jsonPath("$.sinCobrar[0].estado").value("RETIRADO"))
                .andExpect(jsonPath("$.sinCobrar[0].total").value(UNIDAD))
                .andExpect(jsonPath("$.totalSinCobrar").value(6 * UNIDAD))
                .andExpect(jsonPath("$.cierre").value(nullValue()));
    }

    @Test
    void el_cierre_guarda_lo_contado_y_la_diferencia_y_un_dia_se_cierra_una_vez() throws Exception {
        long mp = pedidoDe(5, null);
        long efectivo = pedidoDe(2, null);
        cobrar(duenio, mp, "MERCADO_PAGO").andExpect(status().isOk());
        cobrar(duenio, efectivo, "EFECTIVO").andExpect(status().isOk());

        enviar(post(CIERRE), "{\"contadoMp\":%d,\"contadoEfectivo\":%d,\"nota\":\" faltó un billete \"}"
                .formatted(5 * UNIDAD, 2 * UNIDAD - 10_000L))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value("2026-11-20"))
                .andExpect(jsonPath("$.cierre.esperadoMp").value(5 * UNIDAD))
                .andExpect(jsonPath("$.cierre.esperadoEfectivo").value(2 * UNIDAD))
                .andExpect(jsonPath("$.cierre.contadoMp").value(5 * UNIDAD))
                .andExpect(jsonPath("$.cierre.contadoEfectivo").value(2 * UNIDAD - 10_000L))
                .andExpect(jsonPath("$.cierre.diferenciaMp").value(0))
                .andExpect(jsonPath("$.cierre.diferenciaEfectivo").value(-10_000L))
                .andExpect(jsonPath("$.cierre.diferenciaTotal").value(-10_000L))
                .andExpect(jsonPath("$.cierre.nota").value("faltó un billete"))
                .andExpect(jsonPath("$.cierre.cerradoPor").value("Dueño"))
                .andExpect(jsonPath("$.cierre.creadoEn").exists());

        consultar(CIERRE + "?fecha=2026-11-20").andExpect(jsonPath("$.cierre.diferenciaEfectivo").value(-10_000L));

        enviar(post(CIERRE), "{\"contadoMp\":0,\"contadoEfectivo\":0}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La caja del 20/11/2026 ya está cerrada"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cierre_caja", Long.class)).isEqualTo(1L);

        // the money of a closed day no longer moves
        long tarde = pedidoDe(1, null);
        cobrar(duenio, tarde, "EFECTIVO").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La caja del 20/11/2026 ya está cerrada"));
        accion(mp, "anular-cobro").andExpect(status().isConflict());
        consultar(CIERRE).andExpect(jsonPath("$.esperadoEfectivo").value(2 * UNIDAD));
    }

    /**
     * Pins the current rule (L6, pending the owner's decision): once the day is closed, an order taken
     * that day can still be cancelled, but it can no longer be charged.
     */
    @Test
    void despues_del_cierre_un_pedido_del_dia_se_puede_cancelar_pero_no_cobrar() throws Exception {
        long cancelable = pedidoDe(2, "Se arrepintió");
        long sinCobrar = pedidoDe(3, "Vino tarde");
        enviar(post(CIERRE), "{\"contadoMp\":0,\"contadoEfectivo\":0}").andExpect(status().isCreated());

        accion(cancelable, "cancelar")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"));
        cobrar(duenio, sinCobrar, "MERCADO_PAGO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La caja del 20/11/2026 ya está cerrada"));
        consultar(CIERRE)
                .andExpect(jsonPath("$.esperadoMp").value(0))
                .andExpect(jsonPath("$.sinCobrar[*].id", contains((int) sinCobrar)))
                .andExpect(jsonPath("$.cierre.esperadoMp").value(0));
    }

    @Test
    void montos_negativos_o_faltantes_y_dias_futuros_se_rechazan_sin_guardar() throws Exception {
        enviar(post(CIERRE), "{\"contadoMp\":-1,\"contadoEfectivo\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Los montos contados no pueden ser negativos"));
        enviar(post(CIERRE), "{\"contadoEfectivo\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Faltan los montos contados"));
        enviar(post(CIERRE), "{\"fecha\":\"2026-11-21\",\"contadoMp\":0,\"contadoEfectivo\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("No se puede cerrar la caja de un día que todavía no llegó"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cierre_caja", Long.class)).isZero();
    }

    @Test
    void otro_dia_tiene_su_propia_caja() throws Exception {
        long hoy = pedidoDe(3, null);
        cobrar(duenio, hoy, "EFECTIVO").andExpect(status().isOk());

        consultar(CIERRE + "?fecha=2026-11-19")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.esperadoEfectivo").value(0))
                .andExpect(jsonPath("$.cantidadPedidos").value(0))
                .andExpect(jsonPath("$.sinCobrar", empty()))
                .andExpect(jsonPath("$.porEstado", hasSize(6)));
        enviar(post(CIERRE), "{\"fecha\":\"2026-11-19\",\"contadoMp\":0,\"contadoEfectivo\":0}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fecha").value("2026-11-19"))
                .andExpect(jsonPath("$.cierre.diferenciaTotal").value(0));
        cobrar(duenio, pedidoDe(1, null), "MERCADO_PAGO").andExpect(status().isOk());
    }
}
