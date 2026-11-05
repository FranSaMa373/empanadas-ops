package com.sanmartin.empanadas_backend.stock.internal.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SaldoTest {

    private static Saldo saldoDe(String cantidad) {
        Saldo saldo = new Saldo(new ItemStock(TipoItem.INSUMO, 1L));
        if (new BigDecimal(cantidad).signum() > 0) {
            saldo.ingresar(new BigDecimal(cantidad));
        }
        return saldo;
    }

    @Test
    void un_saldo_nuevo_empieza_en_cero() {
        Saldo saldo = new Saldo(new ItemStock(TipoItem.PRODUCTO, 7L));

        assertThat(saldo.getCantidad()).isEqualByComparingTo("0");
        assertThat(saldo.getItem()).isEqualTo(new ItemStock(TipoItem.PRODUCTO, 7L));
    }

    @Test
    void ingresar_suma_al_saldo() {
        Saldo saldo = saldoDe("1000");

        saldo.ingresar(new BigDecimal("250.5"));

        assertThat(saldo.getCantidad()).isEqualByComparingTo("1250.5");
    }

    @Test
    void ingresar_cero_o_negativo_se_rechaza_y_el_saldo_queda() {
        Saldo saldo = saldoDe("1000");

        assertThatThrownBy(() -> saldo.ingresar(BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> saldo.ingresar(new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);

        assertThat(saldo.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void alcanza_cuando_el_saldo_cubre_lo_pedido_incluido_el_borde() {
        Saldo saldo = saldoDe("1000");

        assertThat(saldo.alcanza(new BigDecimal("999.9999"))).isTrue();
        assertThat(saldo.alcanza(new BigDecimal("1000"))).isTrue();
        assertThat(saldo.alcanza(new BigDecimal("1000.0001"))).isFalse();
    }

    @Test
    void egresar_resta_lo_pedido() {
        Saldo saldo = saldoDe("1000");

        saldo.egresar(new BigDecimal("400"));

        assertThat(saldo.getCantidad()).isEqualByComparingTo("600");
    }

    @Test
    void egresar_todo_deja_el_saldo_en_cero() {
        Saldo saldo = saldoDe("1000");

        saldo.egresar(new BigDecimal("1000"));

        assertThat(saldo.getCantidad()).isEqualByComparingTo("0");
    }

    @Test
    void egresar_mas_de_lo_que_hay_falla_y_el_saldo_queda() {
        Saldo saldo = saldoDe("1000");

        assertThatThrownBy(() -> saldo.egresar(new BigDecimal("1000.0001"))).isInstanceOf(IllegalStateException.class);

        assertThat(saldo.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void egresar_cero_o_negativo_se_rechaza() {
        Saldo saldo = saldoDe("1000");

        assertThatThrownBy(() -> saldo.egresar(BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> saldo.egresar(new BigDecimal("-5"))).isInstanceOf(IllegalArgumentException.class);

        assertThat(saldo.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void egresar_hasta_cero_resta_todo_lo_pedido_si_alcanza() {
        Saldo saldo = saldoDe("5000");

        BigDecimal quitado = saldo.egresarHastaCero(new BigDecimal("2000"));

        assertThat(quitado).isEqualByComparingTo("2000");
        assertThat(saldo.getCantidad()).isEqualByComparingTo("3000");
    }

    @Test
    void egresar_hasta_cero_se_frena_en_cero_y_devuelve_lo_que_realmente_quito() {
        Saldo saldo = saldoDe("1000");

        BigDecimal quitado = saldo.egresarHastaCero(new BigDecimal("5000"));

        assertThat(quitado).isEqualByComparingTo("1000");
        assertThat(saldo.getCantidad()).isEqualByComparingTo("0");
    }

    @Test
    void egresar_hasta_cero_con_saldo_cero_no_quita_nada() {
        Saldo saldo = saldoDe("0");

        BigDecimal quitado = saldo.egresarHastaCero(new BigDecimal("5000"));

        assertThat(quitado).isEqualByComparingTo("0");
        assertThat(saldo.getCantidad()).isEqualByComparingTo("0");
    }

    @Test
    void ajustar_hacia_arriba_devuelve_la_diferencia_positiva() {
        Saldo saldo = saldoDe("1000");

        BigDecimal delta = saldo.ajustar(new BigDecimal("1500"));

        assertThat(delta).isEqualByComparingTo("500");
        assertThat(saldo.getCantidad()).isEqualByComparingTo("1500");
    }

    @Test
    void ajustar_hacia_abajo_devuelve_la_diferencia_negativa() {
        Saldo saldo = saldoDe("1000");

        BigDecimal delta = saldo.ajustar(new BigDecimal("200"));

        assertThat(delta).isEqualByComparingTo("-800");
        assertThat(saldo.getCantidad()).isEqualByComparingTo("200");
    }

    @Test
    void ajustar_al_mismo_valor_devuelve_cero() {
        Saldo saldo = saldoDe("1000");

        assertThat(saldo.ajustar(new BigDecimal("1000.0000"))).isEqualByComparingTo("0");
        assertThat(saldo.getCantidad()).isEqualByComparingTo("1000");
    }

    @Test
    void ajustar_a_un_valor_negativo_se_rechaza_y_el_saldo_queda() {
        Saldo saldo = saldoDe("1000");

        assertThatThrownBy(() -> saldo.ajustar(new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);

        assertThat(saldo.getCantidad()).isEqualByComparingTo("1000");
    }
}
