package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraPreciosTest {

    private static final long COMUN = 1_500_00L, LOMO = 2_000_00L;
    private static final long CARNE = 1L, POLLO = 2L, JYQ = 3L, LOMO_ID = 4L;

    @Test
    void doce_del_mismo_gusto_es_doce_por_la_unidad() {
        PrecioPedido precio = CalculadoraPrecios.precioDe(List.of(new LineaPrecio(CARNE, 12, COMUN)));

        assertThat(precio.total()).isEqualTo(12 * COMUN);
        assertThat(precio.subtotales()).containsExactly(new Subtotal(CARNE, 12, COMUN, 12 * COMUN));
    }

    @Test
    void doce_comunes_de_distintos_gustos_cuestan_lo_mismo_que_una_docena() {
        PrecioPedido precio = CalculadoraPrecios.precioDe(List.of(
                new LineaPrecio(CARNE, 4, COMUN), new LineaPrecio(POLLO, 4, COMUN), new LineaPrecio(JYQ, 4, COMUN)));

        assertThat(precio.total()).isEqualTo(12 * COMUN);
    }

    @Test
    void surtida_con_lomo_suma_cada_tarifa() {
        PrecioPedido precio = CalculadoraPrecios.precioDe(List.of(
                new LineaPrecio(LOMO_ID, 3, LOMO), new LineaPrecio(CARNE, 9, COMUN)));

        assertThat(precio.total()).isEqualTo(3 * LOMO + 9 * COMUN);
    }

    @Test
    void el_mismo_gusto_en_dos_lineas_se_junta() {
        PrecioPedido precio = CalculadoraPrecios.precioDe(List.of(
                new LineaPrecio(CARNE, 7, COMUN), new LineaPrecio(POLLO, 1, COMUN), new LineaPrecio(CARNE, 5, COMUN)));

        assertThat(precio.subtotales()).containsExactly(
                new Subtotal(CARNE, 12, COMUN, 12 * COMUN), new Subtotal(POLLO, 1, COMUN, COMUN));
    }

    @Test
    void margen_por_formato_es_precio_menos_costo() {
        MargenFormatos margen = MargenFormatos.de(COMUN, 600_00L);

        assertThat(margen.unidad()).isEqualTo(900_00L);
        assertThat(margen.mediaDocena()).isEqualTo(6 * 900_00L);
        assertThat(margen.docena()).isEqualTo(12 * 900_00L);
    }

    @Test
    void sin_precio_o_sin_costo_no_hay_margen() {
        assertThat(MargenFormatos.de(COMUN, null)).isNull();
        assertThat(MargenFormatos.de(null, 600_00L)).isNull();
    }

    @Test
    void rango_del_combo_va_del_gusto_mas_caro_al_mas_barato() {
        // 30 empanadas a $40.000; la más barata cuesta $500 y la más cara $900.
        RangoMargen rango = RangoMargen.de(40_000_00L, 30, List.of(700_00L, 500_00L, 900_00L));

        assertThat(rango.minimo()).isEqualTo(40_000_00L - 30 * 900_00L);
        assertThat(rango.maximo()).isEqualTo(40_000_00L - 30 * 500_00L);
    }

    @Test
    void rango_sin_productos_o_con_un_costo_faltante_no_existe() {
        assertThat(RangoMargen.de(40_000_00L, 30, List.of())).isNull();
        assertThat(RangoMargen.de(40_000_00L, 30, Arrays.asList(700_00L, null))).isNull();
    }
}
