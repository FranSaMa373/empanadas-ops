package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CostoVigenteTest {

    private static final LocalDate LUNES = LocalDate.of(2026, 11, 2);
    private static final LocalDate JUEVES = LUNES.plusDays(3);

    @Test
    void un_kilo_de_queso_a_10000_pesos_cuesta_10_pesos_el_gramo() {
        // $10.000 = 1.000.000 centavos; 1 kg = 1000 g -> 1000 centavos/g
        var queso = new CompraHistorica(LUNES, 1L, new BigDecimal("1000"), 1_000_000L);

        assertThat(CostoVigente.de(List.of(queso))).hasValue(new BigDecimal("1000.000000"));
    }

    @Test
    void quince_tapas_a_15000_pesos_cuestan_1000_pesos_cada_una() {
        var tapas = new CompraHistorica(LUNES, 1L, new BigDecimal("15"), 1_500_000L);

        assertThat(CostoVigente.de(List.of(tapas))).hasValue(new BigDecimal("100000.000000"));
    }

    @Test
    void manda_la_compra_de_fecha_mas_reciente_aunque_se_haya_cargado_antes() {
        var jueves = new CompraHistorica(JUEVES, 1L, new BigDecimal("1000"), 1_300_000L);
        var lunesCargadoDespues = new CompraHistorica(LUNES, 2L, new BigDecimal("1000"), 1_000_000L);

        assertThat(CostoVigente.de(List.of(jueves, lunesCargadoDespues))).hasValue(new BigDecimal("1300.000000"));
    }

    @Test
    void con_la_misma_fecha_desempata_la_compra_cargada_ultima() {
        var primera = new CompraHistorica(LUNES, 1L, new BigDecimal("1000"), 1_000_000L);
        var segunda = new CompraHistorica(LUNES, 2L, new BigDecimal("1000"), 1_100_000L);

        assertThat(CostoVigente.de(List.of(segunda, primera))).hasValue(new BigDecimal("1100.000000"));
    }

    @Test
    void sin_compras_no_hay_costo() {
        assertThat(CostoVigente.de(List.of())).isEmpty();
    }

    @Test
    void redondea_a_seis_decimales_half_even() {
        // 100 centavos / 3 g = 33.3333333... -> 33.333333
        var compra = new CompraHistorica(LUNES, 1L, new BigDecimal("3"), 100L);
        assertThat(CostoVigente.de(List.of(compra))).hasValue(new BigDecimal("33.333333"));

        // 1 / 2_000_000 = 0.0000005: an exact tie at scale 6 goes to the even neighbour (0.000000).
        var empate = new CompraHistorica(LUNES, 1L, new BigDecimal("2000000"), 1L);
        assertThat(CostoVigente.de(List.of(empate))).hasValue(new BigDecimal("0.000000"));
    }
}
