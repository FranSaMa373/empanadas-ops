package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FrecuenciaTest {

    @Test
    void cada_frecuencia_pasa_a_semana_y_a_mes_con_52_semanas_y_12_meses() {
        // $5.200 = 520.000 centavos: divisible by 52 and by 12 for every frequency.
        long monto = 520_000L;

        assertThat(TotalFijo.de(monto, Frecuencia.SEMANAL).semanal()).isEqualTo(520_000L);
        assertThat(TotalFijo.de(monto, Frecuencia.SEMANAL).mensual()).isEqualTo(2_253_333L); // 520.000 × 52 / 12 = 2.253.333,33
        assertThat(TotalFijo.de(monto, Frecuencia.QUINCENAL).semanal()).isEqualTo(240_000L);  // × 24 / 52
        assertThat(TotalFijo.de(monto, Frecuencia.QUINCENAL).mensual()).isEqualTo(1_040_000L); // two per month
        assertThat(TotalFijo.de(monto, Frecuencia.MENSUAL).semanal()).isEqualTo(120_000L);     // × 12 / 52
        assertThat(TotalFijo.de(monto, Frecuencia.MENSUAL).mensual()).isEqualTo(520_000L);
        assertThat(TotalFijo.de(monto, Frecuencia.BIMESTRAL).semanal()).isEqualTo(60_000L);    // × 6 / 52
        assertThat(TotalFijo.de(monto, Frecuencia.BIMESTRAL).mensual()).isEqualTo(260_000L);
        assertThat(TotalFijo.de(monto, Frecuencia.ANUAL).semanal()).isEqualTo(10_000L);        // / 52
        assertThat(TotalFijo.de(monto, Frecuencia.ANUAL).mensual()).isEqualTo(43_333L);        // / 12 = 43.333,33
    }

    @Test
    void el_total_se_redondea_una_sola_vez_al_final() {
        // Each line alone is 12/52 = 0,23 centavos a week: rounding per line would give 0.
        TotalFijo uno = TotalFijo.de(1L, Frecuencia.MENSUAL);
        assertThat(uno.semanal()).isZero();

        TotalFijo tres = TotalFijo.CERO.mas(uno).mas(uno).mas(uno);
        assertThat(tres.semanal()).isEqualTo(1L); // 36/52 = 0,69
        assertThat(tres.mensual()).isEqualTo(3L);
    }

    @Test
    void redondea_al_par_en_la_mitad() {
        assertThat(TotalFijo.de(26L, Frecuencia.ANUAL).semanal()).isZero();     // 0,5 → 0
        assertThat(TotalFijo.de(78L, Frecuencia.ANUAL).semanal()).isEqualTo(2L); // 1,5 → 2
        assertThat(TotalFijo.de(6L, Frecuencia.ANUAL).mensual()).isZero();      // 0,5 → 0
        assertThat(TotalFijo.CERO.semanal()).isZero();
        assertThat(TotalFijo.CERO.mensual()).isZero();
    }
}
