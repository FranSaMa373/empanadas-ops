package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnidadCompraTest {

    @Test
    void kilogramo_se_convierte_a_gramos() {
        assertThat(UnidadCompra.KILOGRAMO.aUnidadBase(new BigDecimal("1"), UnidadBase.GRAMO))
                .isEqualByComparingTo("1000");
    }

    @Test
    void litro_se_convierte_a_mililitros() {
        assertThat(UnidadCompra.LITRO.aUnidadBase(new BigDecimal("1.5"), UnidadBase.MILILITRO))
                .isEqualByComparingTo("1500");
    }

    @Test
    void misma_unidad_no_cambia_la_cantidad() {
        assertThat(UnidadCompra.GRAMO.aUnidadBase(new BigDecimal("250"), UnidadBase.GRAMO)).isEqualByComparingTo("250");
        assertThat(UnidadCompra.MILILITRO.aUnidadBase(new BigDecimal("80"), UnidadBase.MILILITRO)).isEqualByComparingTo("80");
        assertThat(UnidadCompra.UNIDAD.aUnidadBase(new BigDecimal("15"), UnidadBase.UNIDAD)).isEqualByComparingTo("15");
    }

    @Test
    void unidad_incompatible_con_la_base_se_rechaza() {
        assertThatThrownBy(() -> UnidadCompra.LITRO.aUnidadBase(BigDecimal.ONE, UnidadBase.GRAMO))
                .isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> UnidadCompra.KILOGRAMO.aUnidadBase(BigDecimal.ONE, UnidadBase.UNIDAD))
                .isInstanceOf(DatoInvalidoException.class);
    }
}
