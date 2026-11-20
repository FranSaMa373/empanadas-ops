package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S12: the cheapest mix of combos plus unit prices that covers the order. */
class CalculadoraCombosTest {

    // $1.500 la común, $2.000 la de lomo (centavos).
    private static final long COMUN = 1_500_00L, LOMO = 2_000_00L;
    private static final long T_COMUN = 1L, T_LOMO = 2L;
    private static final long CARNE = 10L, POLLO = 11L, LOMO_ID = 12L;

    private static final OpcionCombo DOCENA = new OpcionCombo(1L, 12, 16_000_00L, Set.of(T_COMUN));
    private static final OpcionCombo CON_LOMO = new OpcionCombo(2L, 30, 40_000_00L, Set.of(T_COMUN, T_LOMO));
    private static final OpcionCombo SIN_LOMO = new OpcionCombo(3L, 30, 35_000_00L, Set.of(T_COMUN));

    private static LineaTarifada comun(long producto, int cantidad) {
        return new LineaTarifada(producto, T_COMUN, cantidad, COMUN);
    }

    private static LineaTarifada lomo(int cantidad) {
        return new LineaTarifada(LOMO_ID, T_LOMO, cantidad, LOMO);
    }

    @Test
    void dos_docenas_comunes_llevan_dos_docenas_del_combo() {
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 24)), List.of(DOCENA), true);

        assertThat(precio.total()).isEqualTo(32_000_00L);
        assertThat(precio.totalPorUnidad()).isEqualTo(36_000_00L);
        assertThat(precio.combos()).containsExactly(new UsoCombo(1L, 2));
        assertThat(precio.productos()).containsExactly(new SueltasProducto(CARNE, 24, 0, COMUN, 0));
        assertThat(precio.limiteSuperado()).isFalse();
    }

    @Test
    void con_lomo_entra_en_el_combo_con_lomo() {
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(lomo(2), comun(CARNE, 28)),
                List.of(CON_LOMO, SIN_LOMO), true);

        assertThat(precio.total()).isEqualTo(40_000_00L);
        assertThat(precio.totalPorUnidad()).isEqualTo(2 * LOMO + 28 * COMUN);
        assertThat(precio.combos()).containsExactly(new UsoCombo(2L, 1));
        assertThat(precio.productos()).containsExactly(
                new SueltasProducto(LOMO_ID, 2, 0, LOMO, 0), new SueltasProducto(CARNE, 28, 0, COMUN, 0));
    }

    @Test
    void sin_lomo_toma_el_combo_mas_barato_que_lo_abarca() {
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 20), comun(POLLO, 10)),
                List.of(CON_LOMO, SIN_LOMO), true);

        assertThat(precio.total()).isEqualTo(35_000_00L);
        assertThat(precio.combos()).containsExactly(new UsoCombo(3L, 1));
    }

    @Test
    void trece_es_una_docena_y_una_suelta() {
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 8), comun(POLLO, 5)),
                List.of(DOCENA), true);

        assertThat(precio.total()).isEqualTo(16_000_00L + COMUN);
        assertThat(precio.totalPorUnidad()).isEqualTo(13 * COMUN);
        assertThat(precio.combos()).containsExactly(new UsoCombo(1L, 1));
        // The combo takes the first products of the order; the rest goes by unit.
        assertThat(precio.productos()).containsExactly(
                new SueltasProducto(CARNE, 8, 0, COMUN, 0), new SueltasProducto(POLLO, 5, 1, COMUN, COMUN));
    }

    @Test
    void un_combo_mas_caro_o_igual_que_por_unidad_nunca_se_aplica() {
        OpcionCombo caro = new OpcionCombo(9L, 12, 12 * COMUN + 1, Set.of(T_COMUN));
        OpcionCombo igual = new OpcionCombo(8L, 12, 12 * COMUN, Set.of(T_COMUN));

        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 24)), List.of(caro, igual), true);

        assertThat(precio.total()).isEqualTo(24 * COMUN);
        assertThat(precio.combos()).isEmpty();
        assertThat(precio.productos()).containsExactly(new SueltasProducto(CARNE, 24, 24, COMUN, 24 * COMUN));
    }

    @Test
    void el_lomo_no_entra_en_un_combo_solo_de_comunes() {
        // 30 empanadas pero 2 de lomo: "sin lomo" no las abarca, solo caben 28 comunes.
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(lomo(2), comun(CARNE, 28)), List.of(SIN_LOMO), true);

        assertThat(precio.total()).isEqualTo(2 * LOMO + 28 * COMUN);
        assertThat(precio.combos()).isEmpty();
    }

    @Test
    void el_combo_toma_el_lomo_y_deja_suelta_la_comun() {
        // 1 lomo + 12 comunes, docena con lomo: conviene meter el lomo (más caro) y dejar una común.
        OpcionCombo docenaConLomo = new OpcionCombo(4L, 12, 17_000_00L, Set.of(T_COMUN, T_LOMO));

        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 12), lomo(1)),
                List.of(docenaConLomo), true);

        assertThat(precio.total()).isEqualTo(17_000_00L + COMUN);
        assertThat(precio.productos()).containsExactly(
                new SueltasProducto(CARNE, 12, 1, COMUN, COMUN), new SueltasProducto(LOMO_ID, 1, 0, LOMO, 0));
    }

    @Test
    void quitar_combo_cobra_por_unidad() {
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 24)), List.of(DOCENA), false);

        assertThat(precio.total()).isEqualTo(36_000_00L);
        assertThat(precio.totalPorUnidad()).isEqualTo(36_000_00L);
        assertThat(precio.combos()).isEmpty();
        assertThat(precio.productos()).containsExactly(new SueltasProducto(CARNE, 24, 24, COMUN, 36_000_00L));
        assertThat(precio.limiteSuperado()).isFalse();
    }

    @Test
    void empate_prefiere_menos_combos_y_despues_el_de_menor_id() {
        // 24 comunes: 2 docenas ($32.000) o 1 "dos docenas" ($32.000) → menos combos.
        OpcionCombo dosDocenas = new OpcionCombo(7L, 24, 32_000_00L, Set.of(T_COMUN));
        assertThat(CalculadoraCombos.optimo(List.of(comun(CARNE, 24)), List.of(DOCENA, dosDocenas), true).combos())
                .containsExactly(new UsoCombo(7L, 1));

        // Two identical combos: the lower id wins, whatever order they come in.
        OpcionCombo gemelo = new OpcionCombo(5L, 12, 16_000_00L, Set.of(T_COMUN));
        assertThat(CalculadoraCombos.optimo(List.of(comun(CARNE, 12)), List.of(DOCENA, gemelo), true).combos())
                .containsExactly(new UsoCombo(1L, 1));
        assertThat(CalculadoraCombos.optimo(List.of(comun(CARNE, 12)), List.of(gemelo, DOCENA), true).combos())
                .containsExactly(new UsoCombo(1L, 1));
    }

    @Test
    void mas_alla_del_limite_cobra_por_unidad_y_lo_avisa() {
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 24)), List.of(DOCENA), true, 10);

        assertThat(precio.total()).isEqualTo(36_000_00L);
        assertThat(precio.combos()).isEmpty();
        assertThat(precio.limiteSuperado()).isTrue();
    }

    @Test
    void un_pedido_grande_con_varias_tarifas_entra_en_el_limite() {
        OpcionCombo docenaConLomo = new OpcionCombo(4L, 12, 17_000_00L, Set.of(T_COMUN, T_LOMO));
        PrecioConCombos precio = CalculadoraCombos.optimo(List.of(comun(CARNE, 150), lomo(50)),
                List.of(DOCENA, CON_LOMO, SIN_LOMO, docenaConLomo), true);

        assertThat(precio.limiteSuperado()).isFalse();
        assertThat(precio.total()).isLessThan(precio.totalPorUnidad());
    }

    @Test
    void la_misma_tarifa_con_dos_precios_es_un_error() {
        assertThatThrownBy(() -> CalculadoraCombos.optimo(
                List.of(comun(CARNE, 1), new LineaTarifada(POLLO, T_COMUN, 1, COMUN + 1)), List.of(), true))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
