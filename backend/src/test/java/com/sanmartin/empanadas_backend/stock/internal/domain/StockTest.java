package com.sanmartin.empanadas_backend.stock.internal.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The stock decides each change and returns the movement that records it (plain JUnit, like InsumoTest). */
class StockTest {

    private static final ItemStock QUESO = new ItemStock(TipoItem.INSUMO, 1L);
    private static final Instant AHORA = Instant.parse("2026-11-18T12:00:00Z");
    private static final ContextoMovimiento MANUAL =
            new ContextoMovimiento(OrigenMovimiento.EGRESO_MANUAL, Referencia.NINGUNA, "  Pizzas  ", 7L, AHORA);
    private static final ContextoMovimiento COMPRA =
            new ContextoMovimiento(OrigenMovimiento.ANULACION_COMPRA, new Referencia.DeCompra(12L, "CO-12"), null, 7L, AHORA);

    private static Stock stockDe(String cantidad) {
        Stock stock = new Stock(QUESO);
        if (new BigDecimal(cantidad).signum() > 0) {
            stock.ingresar(new BigDecimal(cantidad), MANUAL);
        }
        return stock;
    }

    @Test
    void un_stock_nuevo_empieza_en_cero() {
        Stock stock = new Stock(new ItemStock(TipoItem.PRODUCTO, 7L));

        assertThat(stock.getCantidad()).isEqualByComparingTo("0");
        assertThat(stock.getItem()).isEqualTo(new ItemStock(TipoItem.PRODUCTO, 7L));
    }

    @Test
    void ingresar_suma_y_devuelve_un_ingreso_con_el_saldo_despues_y_el_contexto() {
        Stock stock = stockDe("1000");

        Movimiento m = stock.ingresar(new BigDecimal("250.5"), MANUAL);

        assertThat(stock.getCantidad()).isEqualByComparingTo("1250.5");
        assertThat(m.getItem()).isEqualTo(QUESO);
        assertThat(m.getTipo()).isEqualTo(TipoMovimiento.INGRESO);
        assertThat(m.getOrigen()).isEqualTo(OrigenMovimiento.EGRESO_MANUAL);
        assertThat(m.getCantidad()).isEqualByComparingTo("250.5");
        assertThat(m.getSolicitada()).isNull();
        assertThat(m.getSaldo()).isEqualByComparingTo("1250.5");
        assertThat(m.getMotivo()).isEqualTo("Pizzas");
        assertThat(m.getRegistradoPor()).isEqualTo(7L);
        assertThat(m.getRegistradoEn()).isEqualTo(AHORA);
        assertThat(m.referencia()).isEqualTo(Referencia.NINGUNA);
        assertThat(m.getId()).isNull(); // the caller appends it
    }

    @Test
    void ingresar_cero_o_negativo_se_rechaza_y_el_stock_queda() {
        Stock stock = stockDe("1000");

        assertThatThrownBy(() -> stock.ingresar(BigDecimal.ZERO, MANUAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.ingresar(new BigDecimal("-1"), MANUAL)).isInstanceOf(IllegalArgumentException.class);

        assertThat(stock.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void egresar_resta_y_devuelve_un_egreso_negativo() {
        Stock stock = stockDe("1000");

        Movimiento m = stock.egresar(new BigDecimal("400"), MANUAL);

        assertThat(stock.getCantidad()).isEqualByComparingTo("600");
        assertThat(m.getTipo()).isEqualTo(TipoMovimiento.EGRESO);
        assertThat(m.getCantidad()).isEqualByComparingTo("-400");
        assertThat(m.getSaldo()).isEqualByComparingTo("600");
    }

    @Test
    void egresar_todo_deja_el_stock_en_cero() {
        Stock stock = stockDe("1000");

        Movimiento m = stock.egresar(new BigDecimal("1000"), MANUAL);

        assertThat(stock.getCantidad()).isEqualByComparingTo("0");
        assertThat(m.getSaldo()).isEqualByComparingTo("0");
    }

    @Test
    void egresar_mas_de_lo_que_hay_lanza_stock_insuficiente_con_sus_datos_y_el_stock_queda() {
        Stock stock = stockDe("1000");

        assertThatThrownBy(() -> stock.egresar(new BigDecimal("1000.0001"), MANUAL))
                .isInstanceOfSatisfying(StockInsuficiente.class, e -> {
                    assertThat(e.getItem()).isEqualTo(QUESO);
                    assertThat(e.getDisponible()).isEqualByComparingTo("1000");
                    assertThat(e.getPedido()).isEqualByComparingTo("1000.0001");
                });

        assertThat(stock.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void egresar_cero_o_negativo_se_rechaza() {
        Stock stock = stockDe("1000");

        assertThatThrownBy(() -> stock.egresar(BigDecimal.ZERO, MANUAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.egresar(new BigDecimal("-5"), MANUAL)).isInstanceOf(IllegalArgumentException.class);

        assertThat(stock.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void egresar_hasta_cero_resta_todo_lo_pedido_si_alcanza_sin_solicitada() {
        Stock stock = stockDe("5000");

        Movimiento m = stock.egresarHastaCero(new BigDecimal("2000"), COMPRA);

        assertThat(stock.getCantidad()).isEqualByComparingTo("3000");
        assertThat(m.getTipo()).isEqualTo(TipoMovimiento.EGRESO);
        assertThat(m.getCantidad()).isEqualByComparingTo("-2000");
        assertThat(m.getSolicitada()).isNull();
        assertThat(m.referencia()).isEqualTo(new Referencia.DeCompra(12L, "CO-12"));
        assertThat(m.getCompraId()).isEqualTo(12L);
        assertThat(m.getCompraCodigo()).isEqualTo("CO-12");
        assertThat(m.getLoteId()).isNull();
    }

    @Test
    void egresar_hasta_cero_se_frena_en_cero_y_registra_lo_que_quito_y_lo_pedido() {
        Stock stock = stockDe("1000");

        Movimiento m = stock.egresarHastaCero(new BigDecimal("5000"), COMPRA);

        assertThat(stock.getCantidad()).isEqualByComparingTo("0");
        assertThat(m.getCantidad()).isEqualByComparingTo("-1000");
        assertThat(m.getSolicitada()).isEqualByComparingTo("-5000");
        assertThat(m.getSaldo()).isEqualByComparingTo("0");
    }

    @Test
    void egresar_hasta_cero_con_stock_cero_registra_un_egreso_de_cero_con_lo_pedido() {
        Stock stock = stockDe("0");

        Movimiento m = stock.egresarHastaCero(new BigDecimal("5000"), COMPRA);

        assertThat(stock.getCantidad()).isEqualByComparingTo("0");
        assertThat(m.getTipo()).isEqualTo(TipoMovimiento.EGRESO);
        assertThat(m.getCantidad()).isEqualByComparingTo("0");
        assertThat(m.getSolicitada()).isEqualByComparingTo("-5000");
    }

    @Test
    void ajustar_hacia_arriba_devuelve_un_ingreso_por_la_diferencia() {
        Stock stock = stockDe("1000");

        Optional<Movimiento> m = stock.ajustar(new BigDecimal("1500"), MANUAL);

        assertThat(stock.getCantidad()).isEqualByComparingTo("1500");
        assertThat(m).hasValueSatisfying(mov -> {
            assertThat(mov.getTipo()).isEqualTo(TipoMovimiento.INGRESO);
            assertThat(mov.getCantidad()).isEqualByComparingTo("500");
            assertThat(mov.getSaldo()).isEqualByComparingTo("1500");
        });
    }

    @Test
    void ajustar_hacia_abajo_devuelve_un_egreso_por_la_diferencia() {
        Stock stock = stockDe("1000");

        Optional<Movimiento> m = stock.ajustar(new BigDecimal("200"), MANUAL);

        assertThat(stock.getCantidad()).isEqualByComparingTo("200");
        assertThat(m).hasValueSatisfying(mov -> {
            assertThat(mov.getTipo()).isEqualTo(TipoMovimiento.EGRESO);
            assertThat(mov.getCantidad()).isEqualByComparingTo("-800");
            assertThat(mov.getSaldo()).isEqualByComparingTo("200");
        });
    }

    @Test
    void ajustar_al_mismo_valor_no_devuelve_movimiento() {
        Stock stock = stockDe("1000");

        assertThat(stock.ajustar(new BigDecimal("1000.0000"), MANUAL)).isEmpty();
        assertThat(stock.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void ajustar_a_un_valor_negativo_se_rechaza_y_el_stock_queda() {
        Stock stock = stockDe("1000");

        assertThatThrownBy(() -> stock.ajustar(new BigDecimal("-1"), MANUAL)).isInstanceOf(IllegalArgumentException.class);

        assertThat(stock.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void una_cantidad_con_mas_de_4_decimales_se_rechaza_en_cada_cambio_y_el_stock_queda() {
        Stock stock = stockDe("1000");
        BigDecimal fina = new BigDecimal("1.00001");

        assertThatThrownBy(() -> stock.ingresar(fina, MANUAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.egresar(fina, MANUAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.egresarHastaCero(fina, COMPRA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.ajustar(fina, MANUAL)).isInstanceOf(IllegalArgumentException.class);

        assertThat(stock.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void cuatro_decimales_o_ceros_de_mas_se_aceptan() {
        Stock stock = stockDe("0");

        stock.ingresar(new BigDecimal("1.2345"), MANUAL);
        stock.ingresar(new BigDecimal("1.000000"), MANUAL);

        assertThat(stock.getCantidad()).isEqualByComparingTo("2.2345");
    }

    @Test
    void un_consumo_de_produccion_apunta_a_su_lote() {
        Stock stock = stockDe("1000");
        ContextoMovimiento consumo = new ContextoMovimiento(OrigenMovimiento.CONSUMO_PRODUCCION,
                new Referencia.DeLote(99L), "3 × Carne", 7L, AHORA);

        Movimiento m = stock.egresar(new BigDecimal("300"), consumo);

        assertThat(m.referencia()).isEqualTo(new Referencia.DeLote(99L));
        assertThat(m.getLoteId()).isEqualTo(99L);
        assertThat(m.getCompraId()).isNull();
        assertThat(m.getMotivo()).isEqualTo("3 × Carne");
    }

    @Test
    void un_movimiento_de_pedido_apunta_a_su_pedido() {
        Stock stock = new Stock(new ItemStock(TipoItem.PRODUCTO, 3L));
        stock.ingresar(new BigDecimal("5"), MANUAL);
        ContextoMovimiento pedido = new ContextoMovimiento(OrigenMovimiento.PEDIDO,
                new Referencia.DePedido(37L), "Pedido N° 37", 7L, AHORA);

        Movimiento m = stock.egresar(new BigDecimal("2"), pedido);

        assertThat(m.referencia()).isEqualTo(new Referencia.DePedido(37L));
        assertThat(m.getPedidoId()).isEqualTo(37L);
        assertThat(m.getLoteId()).isNull();
        assertThat(m.getCompraId()).isNull();
        assertThat(m.getOrigen()).isEqualTo(OrigenMovimiento.PEDIDO);
    }
}
