package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompraTest {

    private static Insumo insumo(long id, String nombre, UnidadBase unidad) {
        Insumo insumo = new Insumo(nombre, unidad);
        // The id is assigned by the database; set it here so duplicate detection can compare ids.
        ReflectionTestUtils.setField(insumo, "id", id);
        return insumo;
    }

    private static Compra compra() {
        return Compra.nueva(1, LocalDate.of(2026, 11, 3), "Mayorista", OrigenCompra.MANUAL, 1L);
    }

    @Test
    void un_reemplazo_hereda_el_codigo_y_apunta_a_la_original() {
        Compra original = Compra.nueva(12, LocalDate.of(2026, 11, 3), "Mayorista", OrigenCompra.MANUAL, 1L);
        ReflectionTestUtils.setField(original, "id", 40L);
        original.anular();

        Compra reemplazo = Compra.reemplazoDe(original, LocalDate.of(2026, 11, 3), "Mayorista", OrigenCompra.MANUAL, 1L);

        assertThat(reemplazo.getCodigo()).isEqualTo(12);
        assertThat(reemplazo.getReemplazaA()).isEqualTo(40L);
    }

    @Test
    void no_se_puede_reemplazar_una_compra_vigente() {
        Compra vigente = compra();
        assertThatThrownBy(() -> Compra.reemplazoDe(vigente, LocalDate.of(2026, 11, 3), null, OrigenCompra.MANUAL, 1L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void una_compra_nueva_no_tiene_total() {
        assertThat(compra().getTotalCentavos()).isZero();
    }

    @Test
    void cada_item_agregado_suma_su_costo_al_total() {
        Compra compra = compra();

        compra.addItem(insumo(1, "Queso", UnidadBase.GRAMO), BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);
        assertThat(compra.getTotalCentavos()).isEqualTo(1_000_000);

        compra.addItem(insumo(2, "Tapas", UnidadBase.UNIDAD), new BigDecimal("15"), UnidadCompra.UNIDAD, 1_500_000);
        assertThat(compra.getTotalCentavos()).isEqualTo(2_500_000);
    }

    @Test
    void un_item_rechazado_no_cambia_el_total() {
        Compra compra = compra();
        Insumo queso = insumo(1, "Queso", UnidadBase.GRAMO);
        compra.addItem(queso, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 1_000_000);

        assertThatThrownBy(() -> compra.addItem(queso, BigDecimal.ONE, UnidadCompra.KILOGRAMO, 500_000))
                .isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> compra.addItem(insumo(2, "Aceite", UnidadBase.MILILITRO), BigDecimal.ONE, UnidadCompra.KILOGRAMO, 500_000))
                .isInstanceOf(DatoInvalidoException.class);

        assertThat(compra.getTotalCentavos()).isEqualTo(1_000_000);
        assertThat(compra.getItems()).hasSize(1);
    }
}
