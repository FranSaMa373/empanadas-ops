package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculadoraEquilibrioTest {

    // $420.000 a week of fixed costs, in centavos.
    private static final long SEMANAL = 42_000_000L;
    private static final ProductoEquilibrio CARNE = new ProductoEquilibrio(1L, "Carne", 148_800L);
    private static final ProductoEquilibrio LOMO = new ProductoEquilibrio(2L, "Lomo", 198_300L);
    private static final ProductoEquilibrio HUMITA = new ProductoEquilibrio(3L, "Humita", null);
    private static final ProductoEquilibrio PROMO = new ProductoEquilibrio(4L, "Promo", -200L);
    private static final ProductoEquilibrio REGALO = new ProductoEquilibrio(5L, "Regalo", 0L);

    private static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void el_que_mas_deja_da_el_minimo_y_el_que_menos_el_maximo() {
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(SEMANAL, 6, List.of(CARNE, HUMITA, LOMO));

        // 42.000.000 / 198.300 = 211,8 → 212 empanadas = 17,67 docenas; 212 / 72 = 2,94 por día
        assertThat(punto.minimo()).isEqualTo(new EscenarioEquilibrio("Lomo", 198_300L, 212L, d("17.7"), d("2.9")));
        // 42.000.000 / 148.800 = 282,3 → 283 empanadas = 23,58 docenas; 283 / 72 = 3,93 por día
        assertThat(punto.maximo()).isEqualTo(new EscenarioEquilibrio("Carne", 148_800L, 283L, d("23.6"), d("3.9")));
        assertThat(punto.sinMargen()).containsExactly("Humita");
        assertThat(punto.noCubren()).isEmpty();
    }

    @Test
    void por_dia_divide_las_docenas_por_los_dias_abiertos() {
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(SEMANAL, 5, List.of(CARNE, LOMO));

        assertThat(punto.minimo().docenasDia()).isEqualTo(d("3.5")); // 212 / 60 = 3,53
        assertThat(punto.maximo().docenasDia()).isEqualTo(d("4.7")); // 283 / 60 = 4,72
    }

    @Test
    void cerrado_toda_la_semana_no_hay_cifra_por_dia() {
        // pedidos S15: "Días que abre" is derived from the week's hours and can be 0
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(SEMANAL, 0, List.of(CARNE, LOMO));

        assertThat(punto.minimo()).isEqualTo(new EscenarioEquilibrio("Lomo", 198_300L, 212L, d("17.7"), null));
        assertThat(punto.maximo().docenasDia()).isNull();
        assertThatThrownBy(() -> CalculadoraEquilibrio.calcular(SEMANAL, 8, List.of(CARNE)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Los días abiertos tienen que ser entre 0 y 7");
        assertThatThrownBy(() -> CalculadoraEquilibrio.calcular(SEMANAL, -1, List.of(CARNE)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void redondea_la_docena_a_un_decimal_hacia_arriba_en_la_mitad() {
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(1_800L, 2,
                List.of(new ProductoEquilibrio(1L, "Carne", 100L)));

        // 18 empanadas = 1,5 docenas; por día 0,75 → 0,8
        assertThat(punto.minimo()).isEqualTo(new EscenarioEquilibrio("Carne", 100L, 18L, d("1.5"), d("0.8")));
        assertThat(punto.maximo()).isEqualTo(punto.minimo());
    }

    @Test
    void con_margen_cero_o_negativo_el_maximo_no_se_cubre() {
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(SEMANAL, 6, List.of(CARNE, PROMO, LOMO, REGALO));

        assertThat(punto.minimo().producto()).isEqualTo("Lomo");
        assertThat(punto.maximo()).isNull();
        assertThat(punto.noCubren()).containsExactly("Promo", "Regalo");
        assertThat(punto.sinMargen()).isEmpty();
    }

    @Test
    void sin_ningun_margen_positivo_no_hay_rango() {
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(SEMANAL, 6, List.of(HUMITA, PROMO));

        assertThat(punto.minimo()).isNull();
        assertThat(punto.maximo()).isNull();
        assertThat(punto.sinMargen()).containsExactly("Humita");
        assertThat(punto.noCubren()).containsExactly("Promo");
    }

    @Test
    void sin_productos_no_hay_rango() {
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(SEMANAL, 6, List.of());

        assertThat(punto.minimo()).isNull();
        assertThat(punto.maximo()).isNull();
        assertThat(punto.sinMargen()).isEmpty();
        assertThat(punto.noCubren()).isEmpty();
    }

    @Test
    void sin_costos_fijos_no_hace_falta_vender_nada() {
        EscenarioEquilibrio cero = new EscenarioEquilibrio(null, null, 0L, d("0.0"), d("0.0"));

        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(0L, 6, List.of(CARNE, LOMO, HUMITA, PROMO));

        assertThat(punto.minimo()).isEqualTo(cero);
        assertThat(punto.maximo()).isEqualTo(cero);
        assertThat(punto.sinMargen()).containsExactly("Humita");
        assertThat(punto.noCubren()).containsExactly("Promo");
    }
}
