package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** D1 (business day) and the number of the day. The opening hours (S15) are in {@link JornadaSemanalTest}. */
class PedidoHorarioTest {

    @Test
    void el_dia_de_negocio_es_el_de_argentina() {
        // 02:30 UTC on the 21st is 23:30 of the 20th in Buenos Aires
        Instant tarde = Instant.parse("2026-11-21T02:30:00Z");
        assertThat(DiaDeNegocio.fecha(tarde)).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(DiaDeNegocio.hora(tarde)).isEqualTo(LocalTime.of(23, 30));
        // D1: after midnight it is already the next day (nights past midnight are not handled yet)
        assertThat(DiaDeNegocio.fecha(Instant.parse("2026-11-21T03:10:00Z"))).isEqualTo(LocalDate.of(2026, 11, 21));
    }

    @Test
    void el_numero_del_dia_arranca_en_1_y_sigue_del_ultimo() {
        assertThat(NumeroDelDia.siguiente(null)).isEqualTo(1);
        assertThat(NumeroDelDia.siguiente(40)).isEqualTo(41);
    }
}
