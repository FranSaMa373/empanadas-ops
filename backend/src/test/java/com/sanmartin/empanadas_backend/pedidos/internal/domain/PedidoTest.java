package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S4 state machine, S9 identity, D3 frozen prices. */
class PedidoTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 20);
    private static final Instant AHORA = Instant.parse("2026-11-20T23:02:00Z");

    private static Pedido pedido(List<LineaNueva> lineas) {
        return Pedido.tomar(HOY, 41, LocalTime.of(20, 30), " María ", "  ", true, lineas, 2_400_000L, 2_640_000L,
                List.of(new ComboDelPedido(7L, "Docena", 12, 2_400_000L, 1)), 3L);
    }

    private static Pedido pedido() {
        return pedido(List.of(new LineaNueva(1L, "Carne picante", "C. picante", 3, 2, 220_000L),
                new LineaNueva(2L, "Jamón y queso", "JyQ", 0, 7, 220_000L)));
    }

    @Test
    void nace_tomado_sin_pagar_con_precios_y_totales_congelados() {
        Pedido p = pedido();

        assertThat(p.getEstado()).isEqualTo(EstadoPedido.TOMADO);
        assertThat(p.getPago()).isEqualTo(EstadoPago.SIN_PAGAR);
        assertThat(p.getMedioPago()).isNull();
        assertThat(p.getCanal()).isEqualTo(CanalPedido.MANUAL);
        assertThat(p.getNumeroDelDia()).isEqualTo(41);
        assertThat(p.getFecha()).isEqualTo(HOY);
        assertThat(p.getNombre()).isEqualTo("María");
        assertThat(p.getTelefono()).as("blank phone = none").isNull();
        assertThat(p.getTotal()).isEqualTo(2_400_000L);
        assertThat(p.getTotalPorUnidad()).isEqualTo(2_640_000L);
        assertThat(p.getCombos()).singleElement()
                .satisfies(c -> {
                    assertThat(c.getNombre()).isEqualTo("Docena");
                    assertThat(c.getVeces()).isEqualTo(1);
                    assertThat(c.getPrecio()).isEqualTo(2_400_000L);
                });
        assertThat(p.getLineas()).extracting(PedidoLinea::getNombreCorto).containsExactly("C. picante", "JyQ");
        assertThat(p.getLineas()).extracting(PedidoLinea::getPrecioUnidad).containsOnly(220_000L);
        assertThat(p.cantidadEmpanadas()).isEqualTo(12);
        assertThat(p.horno()).isEqualTo(3);
        assertThat(p.fritas()).isEqualTo(9);
        assertThat(p.getAvisosStock()).isEmpty();
    }

    @Test
    void sin_empanadas_cantidades_negativas_o_producto_repetido_no_se_toma() {
        assertThatThrownBy(() -> pedido(List.of()))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El pedido no tiene empanadas");
        assertThatThrownBy(() -> pedido(List.of(new LineaNueva(1L, "Carne", "Carne", 0, 0, 1L))))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El pedido no tiene empanadas");
        assertThatThrownBy(() -> pedido(List.of(new LineaNueva(1L, "Carne", "Carne", -1, 3, 1L))))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("Las cantidades no pueden ser negativas");
        assertThatThrownBy(() -> pedido(List.of(new LineaNueva(1L, "Carne", "Carne", 1, 0, 1L),
                new LineaNueva(1L, "Carne", "Carne", 0, 1, 1L))))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El producto Carne está repetido en el pedido");
    }

    @Test
    void nombre_y_telefono_demasiado_largos_se_rechazan() {
        String largo = "x".repeat(61);
        assertThatThrownBy(() -> Pedido.tomar(HOY, 1, null, largo, null, true,
                List.of(new LineaNueva(1L, "Carne", "Carne", 1, 0, 1L)), 1L, 1L, List.of(), 3L))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El nombre puede tener hasta 60 caracteres");
        assertThatThrownBy(() -> Pedido.tomar(HOY, 1, null, null, "1".repeat(31), true,
                List.of(new LineaNueva(1L, "Carne", "Carne", 1, 0, 1L)), 1L, 1L, List.of(), 3L))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El teléfono puede tener hasta 30 caracteres");
    }

    @Test
    void imprimir_pasa_a_en_preparacion_una_sola_vez() {
        Pedido p = pedido();

        assertThat(p.marcarImpreso(AHORA)).as("first print takes the stock").isTrue();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(p.getImpresoEn()).isEqualTo(AHORA);

        assertThat(p.marcarImpreso(AHORA.plusSeconds(60))).as("reprint changes nothing").isFalse();
        assertThat(p.getImpresoEn()).isEqualTo(AHORA);
        p.listo();
        assertThat(p.marcarImpreso(AHORA)).isFalse();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.PARA_RETIRAR);
    }

    @Test
    void camino_completo_tomado_preparacion_listo_retirado() {
        Pedido p = pedido();
        p.marcarImpreso(AHORA);
        p.listo();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.PARA_RETIRAR);
        p.retirar(AHORA);
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.RETIRADO);
        assertThat(p.getRetiradoEn()).isEqualTo(AHORA);
    }

    /** S13 (c), L16: "No: primero Listo, después Retirado" (overrules L6 decision #1). */
    @Test
    void retirar_desde_en_preparacion_da_409_primero_listo_y_no_cambia_nada() {
        Pedido p = pedido();
        p.marcarImpreso(AHORA);

        assertThatThrownBy(() -> p.retirar(AHORA)).isInstanceOf(ConflictoException.class)
                .hasMessage("Primero pasá el pedido N° 41 a Para retirar");
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(p.getRetiradoEn()).isNull();

        p.listo();
        p.retirar(AHORA);
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.RETIRADO);
    }

    @Test
    void transiciones_prohibidas_dan_409() {
        Pedido tomado = pedido();
        assertThatThrownBy(tomado::listo).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 todavía no se imprimió");
        assertThatThrownBy(() -> tomado.retirar(AHORA)).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 todavía no se imprimió");

        Pedido listo = pedido();
        listo.marcarImpreso(AHORA);
        listo.listo();
        assertThatThrownBy(listo::listo).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya está para retirar");

        Pedido retirado = pedido();
        retirado.marcarImpreso(AHORA);
        retirado.listo();
        retirado.retirar(AHORA);
        assertThatThrownBy(retirado::listo).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya fue retirado");
        assertThatThrownBy(() -> retirado.retirar(AHORA)).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya fue retirado");
        assertThatThrownBy(() -> retirado.cancelar(AHORA)).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya fue retirado");

        Pedido cancelado = pedido();
        cancelado.cancelar(AHORA);
        assertThat(cancelado.getEstado()).isEqualTo(EstadoPedido.CANCELADO);
        for (Runnable r : List.<Runnable>of(() -> cancelado.marcarImpreso(AHORA), cancelado::listo,
                () -> cancelado.retirar(AHORA), () -> cancelado.cobrar(MedioPago.EFECTIVO, AHORA),
                () -> cancelado.cancelar(AHORA))) {
            assertThatThrownBy(r::run).isInstanceOf(ConflictoException.class)
                    .hasMessage("El pedido N° 41 está cancelado");
        }
        assertThat(cancelado.getEstado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(cancelado.getPago()).isEqualTo(EstadoPago.SIN_PAGAR);
    }

    @Test
    void en_camino_existe_pero_no_hay_transicion_hacia_el() {
        assertThat(EstadoPedido.valueOf("EN_CAMINO")).isNotNull();
        Pedido p = pedido();
        p.marcarImpreso(AHORA);
        p.listo();
        p.retirar(AHORA);
        assertThat(p.getEstado()).isNotEqualTo(EstadoPedido.EN_CAMINO);
    }

    // ---------- backward moves and the no-print forward move (S2) ----------

    private static Pedido enPreparacion() {
        Pedido p = pedido();
        p.marcarImpreso(AHORA);
        return p;
    }

    private static Pedido paraRetirar() {
        Pedido p = enPreparacion();
        p.listo();
        return p;
    }

    @Test
    void volver_retrocede_un_paso_y_conserva_la_impresion() {
        Pedido p = paraRetirar();

        p.volver();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(p.getImpresoEn()).isEqualTo(AHORA);

        p.volver();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.TOMADO);
        assertThat(p.getImpresoEn()).as("it stays printed").isEqualTo(AHORA);
    }

    @Test
    void volver_desde_en_camino_va_a_en_preparacion() {
        // EN_CAMINO shares the "Para retirar / En camino" column; no transition reaches it yet.
        Pedido p = enPreparacion();
        ReflectionTestUtils.setField(p, "estado", EstadoPedido.EN_CAMINO);

        p.volver();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(p.getImpresoEn()).isEqualTo(AHORA);
    }

    @Test
    void volver_desde_pendiente_entregado_o_cancelado_da_409_y_no_cambia_nada() {
        Pedido tomado = pedido();
        assertThatThrownBy(tomado::volver).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya está pendiente");
        assertThat(tomado.getEstado()).isEqualTo(EstadoPedido.TOMADO);
        assertThat(tomado.getImpresoEn()).isNull();

        Pedido retirado = paraRetirar();
        retirado.retirar(AHORA);
        assertThatThrownBy(retirado::volver).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya fue retirado");
        assertThat(retirado.getEstado()).isEqualTo(EstadoPedido.RETIRADO);
        assertThat(retirado.getRetiradoEn()).isEqualTo(AHORA);

        Pedido cancelado = paraRetirar();
        cancelado.cancelar(AHORA);
        assertThatThrownBy(cancelado::volver).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 está cancelado");
        assertThat(cancelado.getEstado()).isEqualTo(EstadoPedido.CANCELADO);
    }

    @Test
    void preparar_pasa_a_en_preparacion_sin_imprimir_solo_si_ya_se_imprimio() {
        Pedido nuevo = pedido();
        assertThatThrownBy(nuevo::preparar).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 todavía no se imprimió: imprimilo para prepararlo");
        assertThat(nuevo.getEstado()).isEqualTo(EstadoPedido.TOMADO);
        assertThat(nuevo.getImpresoEn()).isNull();

        Pedido p = enPreparacion();
        p.volver();
        p.preparar();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);
        assertThat(p.getImpresoEn()).as("the first print stays").isEqualTo(AHORA);
    }

    @Test
    void preparar_fuera_de_pendiente_da_409_y_no_cambia_nada() {
        Pedido enPreparacion = enPreparacion();
        assertThatThrownBy(enPreparacion::preparar).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya está en preparación");
        assertThat(enPreparacion.getEstado()).isEqualTo(EstadoPedido.EN_PREPARACION);

        Pedido paraRetirar = paraRetirar();
        assertThatThrownBy(paraRetirar::preparar).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya está para retirar");
        assertThat(paraRetirar.getEstado()).isEqualTo(EstadoPedido.PARA_RETIRAR);

        Pedido retirado = paraRetirar();
        retirado.retirar(AHORA);
        assertThatThrownBy(retirado::preparar).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya fue retirado");
        assertThat(retirado.getEstado()).isEqualTo(EstadoPedido.RETIRADO);

        Pedido cancelado = enPreparacion();
        cancelado.volver();
        cancelado.cancelar(AHORA);
        assertThatThrownBy(cancelado::preparar).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 está cancelado");
        assertThat(cancelado.getEstado()).isEqualTo(EstadoPedido.CANCELADO);
    }

    @Test
    void reimprimir_un_pedido_que_volvio_a_pendiente_no_cambia_nada() {
        Pedido p = enPreparacion();
        p.volver();

        assertThat(p.marcarImpreso(AHORA.plusSeconds(60))).as("a reprint, never a first print").isFalse();
        assertThat(p.getEstado()).as("reprinting never moves it").isEqualTo(EstadoPedido.TOMADO);
        assertThat(p.getImpresoEn()).isEqualTo(AHORA);
    }

    @Test
    void listo_desde_un_pendiente_ya_impreso_da_409_y_pide_prepararlo() {
        Pedido p = enPreparacion();
        p.volver();

        assertThatThrownBy(p::listo).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 está pendiente: primero pasalo a En preparación");
        assertThatThrownBy(() -> p.retirar(AHORA)).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 está pendiente: primero pasalo a En preparación");
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.TOMADO);
    }

    @Test
    void cobrar_es_independiente_de_la_preparacion() {
        Pedido p = pedido();
        p.cobrar(MedioPago.MERCADO_PAGO, AHORA);
        assertThat(p.getPago()).isEqualTo(EstadoPago.PAGADO);
        assertThat(p.getMedioPago()).isEqualTo(MedioPago.MERCADO_PAGO);
        assertThat(p.getCobradoEn()).isEqualTo(AHORA);
        assertThat(p.getEstado()).as("paying does not move the preparation").isEqualTo(EstadoPedido.TOMADO);

        assertThatThrownBy(() -> p.cobrar(MedioPago.EFECTIVO, AHORA)).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 ya está cobrado");
        assertThat(p.getMedioPago()).isEqualTo(MedioPago.MERCADO_PAGO);

        p.anularCobro();
        assertThat(p.getPago()).isEqualTo(EstadoPago.SIN_PAGAR);
        assertThat(p.getMedioPago()).isNull();
        assertThat(p.getCobradoEn()).isNull();
        assertThatThrownBy(p::anularCobro).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 no está cobrado");
        assertThatThrownBy(() -> p.cobrar(null, AHORA)).isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Elegí cómo pagó: Mercado Pago o efectivo");
    }

    @Test
    void cancelar_vale_impreso_o_no_y_un_pedido_cobrado_no_se_cancela() {
        // Whether stock comes back is the stock port's call (what the order took), not the print.
        Pedido sinImprimir = pedido();
        sinImprimir.cancelar(AHORA);
        assertThat(sinImprimir.getEstado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(sinImprimir.getCanceladoEn()).isEqualTo(AHORA);

        Pedido impreso = pedido();
        impreso.marcarImpreso(AHORA);
        impreso.listo();
        impreso.cancelar(AHORA);
        assertThat(impreso.getEstado()).isEqualTo(EstadoPedido.CANCELADO);

        Pedido cobrado = pedido();
        cobrado.cobrar(MedioPago.EFECTIVO, AHORA);
        assertThatThrownBy(() -> cobrado.cancelar(AHORA)).isInstanceOf(ConflictoException.class)
                .hasMessage("El pedido N° 41 está cobrado: primero anulá el cobro");
        assertThat(cobrado.getEstado()).isEqualTo(EstadoPedido.TOMADO);
    }

    @Test
    void los_avisos_de_stock_quedan_guardados() {
        Pedido p = pedido();
        p.marcarImpreso(AHORA);
        p.registrarAvisosStock(List.of("Carne: se produjeron 3"));
        assertThat(p.getAvisosStock()).containsExactly("Carne: se produjeron 3");
    }
}
