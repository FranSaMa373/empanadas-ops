package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InsumoTest {

    @Test
    void renombrar_guarda_el_nombre_sin_espacios_alrededor() {
        Insumo queso = new Insumo("Queso muzzarella", UnidadBase.GRAMO);

        queso.rename("  Queso muzzarella Benavidez ");

        assertThat(queso.getNombre()).isEqualTo("Queso muzzarella Benavidez");
    }

    @Test
    void un_nombre_vacio_se_rechaza_y_el_anterior_queda() {
        Insumo queso = new Insumo("Queso", UnidadBase.GRAMO);

        assertThatThrownBy(() -> queso.rename("   ")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> queso.rename(null)).isInstanceOf(DatoInvalidoException.class);

        assertThat(queso.getNombre()).isEqualTo("Queso");
    }

    @Test
    void desactivar_y_reactivar() {
        Insumo queso = new Insumo("Queso", UnidadBase.GRAMO);
        assertThat(queso.isActivo()).isTrue();

        queso.deactivate();
        assertThat(queso.isActivo()).isFalse();

        queso.activate();
        assertThat(queso.isActivo()).isTrue();
    }

    @Test
    void desactivar_uno_inactivo_o_reactivar_uno_activo_es_un_conflicto() {
        Insumo queso = new Insumo("Queso", UnidadBase.GRAMO);

        assertThatThrownBy(queso::activate).isInstanceOf(ConflictoException.class);
        assertThat(queso.isActivo()).isTrue();

        queso.deactivate();
        assertThatThrownBy(queso::deactivate).isInstanceOf(ConflictoException.class);
        assertThat(queso.isActivo()).isFalse();
    }

    @Test
    void cambiar_la_unidad_base() {
        Insumo aceite = new Insumo("Aceite", UnidadBase.GRAMO);

        aceite.changeUnidadBase(UnidadBase.MILILITRO);

        assertThat(aceite.getUnidadBase()).isEqualTo(UnidadBase.MILILITRO);
    }
}
