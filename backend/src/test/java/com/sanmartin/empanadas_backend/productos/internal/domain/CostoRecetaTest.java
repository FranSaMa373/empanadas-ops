package com.sanmartin.empanadas_backend.productos.internal.domain;

import com.sanmartin.empanadas_backend.productos.EstadoCosto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CostoRecetaTest {

    private static LineaReceta linea(long insumoId, String cantidad) {
        return new LineaReceta(insumoId, new BigDecimal(cantidad));
    }

    @Test
    void sin_receta_no_tiene_costo() {
        CostoReceta costo = CostoReceta.sinReceta();

        assertThat(costo.estado()).isEqualTo(EstadoCosto.SIN_RECETA);
        assertThat(costo.centavosPorUnidad()).isNull();
        assertThat(costo.insumosSinCosto()).isZero();
    }

    @Test
    void por_empanada_suma_cantidad_por_costo_unitario() {
        // 1 tapa a 125,5 c/u + 100 g de queso a 1,2345 c/g + 5 ciruelas a 30 c/u = 398,95 -> 399
        Map<Long, BigDecimal> costos = Map.of(
                1L, new BigDecimal("125.5"), 2L, new BigDecimal("1.2345"), 3L, new BigDecimal("30"));

        CostoReceta costo = CostoReceta.de(1, List.of(linea(1, "1"), linea(2, "100"), linea(3, "5")), costos::get);

        assertThat(costo.estado()).isEqualTo(EstadoCosto.COMPLETO);
        assertThat(costo.centavosPorUnidad()).isEqualTo(399L);
        assertThat(costo.insumosSinCosto()).isZero();
    }

    @Test
    void por_tanda_divide_por_el_rinde() {
        // 5 kg de carne a 1,1 c/g + 3 kg de cebolla a 0,3 c/g = 6400 por tanda de 12 -> 533,33 -> 533
        Map<Long, BigDecimal> costos = Map.of(1L, new BigDecimal("1.1"), 2L, new BigDecimal("0.3"));

        CostoReceta costo = CostoReceta.de(12, List.of(linea(1, "5000"), linea(2, "3000")), costos::get);

        assertThat(costo.centavosPorUnidad()).isEqualTo(533L);
    }

    @Test
    void redondea_una_sola_vez_al_final() {
        // Each line is 0,5 centavos: rounding each one (half even) would give 0 + 0; the total 1 is right.
        Map<Long, BigDecimal> costos = Map.of(1L, new BigDecimal("0.5"), 2L, new BigDecimal("0.5"));

        CostoReceta costo = CostoReceta.de(1, List.of(linea(1, "1"), linea(2, "1")), costos::get);

        assertThat(costo.centavosPorUnidad()).isEqualTo(1L);
    }

    @Test
    void un_insumo_sin_costo_deja_el_costo_incompleto_sin_numero() {
        Map<Long, BigDecimal> costos = new HashMap<>();
        costos.put(1L, new BigDecimal("200"));
        costos.put(2L, null); // never bought

        CostoReceta costo = CostoReceta.de(1, List.of(linea(1, "1"), linea(2, "100")), costos::get);

        assertThat(costo.estado()).isEqualTo(EstadoCosto.INCOMPLETO);
        assertThat(costo.centavosPorUnidad()).isNull();
        assertThat(costo.insumosSinCosto()).isEqualTo(1);
    }
}
