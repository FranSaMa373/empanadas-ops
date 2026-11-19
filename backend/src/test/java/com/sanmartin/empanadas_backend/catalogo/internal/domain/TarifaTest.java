package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TarifaTest {

    @Test
    void la_docena_y_la_media_son_la_unidad_por_12_y_por_6() {
        Tarifa lomo = new Tarifa("Lomo", 2_000_00L);

        assertThat(lomo.getPrecioUnidad()).isEqualTo(2_000_00L);
        assertThat(lomo.precioMediaDocena()).isEqualTo(12_000_00L);
        assertThat(lomo.precioDocena()).isEqualTo(24_000_00L);
    }

    @Test
    void el_precio_tiene_que_ser_positivo_y_el_nombre_obligatorio() {
        assertThatThrownBy(() -> new Tarifa("Lomo", 0L))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El precio por unidad tiene que ser mayor a 0");
        assertThatThrownBy(() -> new Tarifa("Lomo", null))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El precio por unidad es obligatorio");
        assertThatThrownBy(() -> new Tarifa(" ", 2_000_00L))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El nombre es obligatorio");
    }

    @Test
    void desactivar_y_reactivar() {
        Tarifa lomo = new Tarifa("Lomo", 2_000_00L);

        lomo.deactivate();
        assertThat(lomo.isActivo()).isFalse();
        assertThatThrownBy(lomo::deactivate).isInstanceOf(ConflictoException.class)
                .hasMessage("La tarifa 'Lomo' ya está inactiva");
        lomo.activate();
        assertThat(lomo.isActivo()).isTrue();
        assertThatThrownBy(lomo::activate).isInstanceOf(ConflictoException.class)
                .hasMessage("La tarifa 'Lomo' ya está activa");
    }
}
