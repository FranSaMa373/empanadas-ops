package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CostoFijoTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 19);

    private static CostoFijo alquiler() {
        return new CostoFijo("  Alquiler ", CategoriaCosto.ALQUILER, Frecuencia.MENSUAL, 50_000_000L, null, HOY);
    }

    @Test
    void se_crea_con_su_primer_monto_vigente_desde_hoy() {
        CostoFijo alquiler = alquiler();

        assertThat(alquiler.getConcepto()).isEqualTo("Alquiler");
        assertThat(alquiler.isActivo()).isTrue();
        assertThat(alquiler.montoVigente(HOY).getMonto()).isEqualTo(50_000_000L);
        assertThat(alquiler.montoVigente(HOY).getVigenteDesde()).isEqualTo(HOY);
        assertThat(alquiler.historial()).hasSize(1);
    }

    @Test
    void el_monto_actual_es_el_ultimo_con_fecha_hasta_hoy() {
        CostoFijo alquiler = new CostoFijo("Alquiler", CategoriaCosto.ALQUILER, Frecuencia.MENSUAL, 40_000_000L,
                LocalDate.of(2026, 1, 1), HOY);
        alquiler.agregarMonto(50_000_000L, LocalDate.of(2026, 7, 1), HOY);
        // A late correction dated before the current one does not replace it.
        alquiler.agregarMonto(45_000_000L, LocalDate.of(2026, 4, 1), HOY);

        assertThat(alquiler.montoVigente(HOY).getMonto()).isEqualTo(50_000_000L);
        assertThat(alquiler.montoVigente(LocalDate.of(2026, 5, 10)).getMonto()).isEqualTo(45_000_000L);
        assertThat(alquiler.montoVigente(LocalDate.of(2026, 2, 1)).getMonto()).isEqualTo(40_000_000L);
        assertThat(alquiler.historial()).extracting(CostoFijoMonto::getVigenteDesde)
                .containsExactly(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 1, 1));
    }

    @Test
    void sin_fecha_el_monto_nuevo_rige_desde_hoy() {
        CostoFijo alquiler = new CostoFijo("Alquiler", CategoriaCosto.ALQUILER, Frecuencia.MENSUAL, 40_000_000L,
                HOY.minusMonths(1), HOY);
        alquiler.agregarMonto(55_000_000L, null, HOY);

        assertThat(alquiler.montoVigente(HOY).getMonto()).isEqualTo(55_000_000L);
        assertThat(alquiler.montoVigente(HOY).getVigenteDesde()).isEqualTo(HOY);
    }

    @Test
    void una_fecha_futura_es_400_y_no_cambia_el_historial() {
        CostoFijo alquiler = alquiler();

        assertThatThrownBy(() -> alquiler.agregarMonto(1L, HOY.plusDays(1), HOY))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La fecha del monto no puede ser futura");
        assertThatThrownBy(() -> new CostoFijo("Luz", CategoriaCosto.SERVICIOS, Frecuencia.BIMESTRAL, 1L,
                HOY.plusDays(1), HOY))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La fecha del monto no puede ser futura");
        assertThat(alquiler.historial()).hasSize(1);
    }

    @Test
    void dos_montos_con_la_misma_fecha_es_409() {
        CostoFijo alquiler = alquiler();

        assertThatThrownBy(() -> alquiler.agregarMonto(60_000_000L, HOY, HOY))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("'Alquiler' ya tiene un monto desde el 19/11/2026: cargá otra fecha");
        assertThat(alquiler.historial()).hasSize(1);
        assertThat(alquiler.montoVigente(HOY).getMonto()).isEqualTo(50_000_000L);
    }

    @Test
    void el_monto_tiene_que_ser_positivo_y_los_datos_obligatorios() {
        assertThatThrownBy(() -> new CostoFijo("Luz", CategoriaCosto.SERVICIOS, Frecuencia.BIMESTRAL, 0L, null, HOY))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El monto tiene que ser mayor a 0");
        assertThatThrownBy(() -> new CostoFijo("Luz", CategoriaCosto.SERVICIOS, Frecuencia.BIMESTRAL, null, null, HOY))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El monto es obligatorio");
        assertThatThrownBy(() -> new CostoFijo(" ", CategoriaCosto.SERVICIOS, Frecuencia.BIMESTRAL, 1L, null, HOY))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El concepto es obligatorio");
        assertThatThrownBy(() -> new CostoFijo("Luz", null, Frecuencia.BIMESTRAL, 1L, null, HOY))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La categoría es obligatoria");
        assertThatThrownBy(() -> new CostoFijo("Luz", CategoriaCosto.SERVICIOS, null, 1L, null, HOY))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La frecuencia es obligatoria");
        assertThatThrownBy(() -> alquiler().agregarMonto(-5L, null, HOY.minusDays(1)))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El monto tiene que ser mayor a 0");
    }

    @Test
    void renombrar_recategorizar_y_cambiar_frecuencia_no_toca_los_montos() {
        CostoFijo costo = alquiler();
        costo.update(" Sueldo Ana ", CategoriaCosto.SUELDOS, Frecuencia.QUINCENAL);

        assertThat(costo.getConcepto()).isEqualTo("Sueldo Ana");
        assertThat(costo.getCategoria()).isEqualTo(CategoriaCosto.SUELDOS);
        assertThat(costo.getFrecuencia()).isEqualTo(Frecuencia.QUINCENAL);
        assertThat(costo.historial()).hasSize(1);
        assertThat(costo.totalVigente(HOY).semanal()).isEqualTo(23_076_923L); // 50.000.000 × 24 / 52 = 23.076.923,08
    }

    @Test
    void desactivar_y_reactivar() {
        CostoFijo costo = alquiler();

        costo.deactivate();
        assertThat(costo.isActivo()).isFalse();
        assertThatThrownBy(costo::deactivate).isInstanceOf(ConflictoException.class)
                .hasMessage("El costo fijo 'Alquiler' ya está inactivo");
        costo.activate();
        assertThat(costo.isActivo()).isTrue();
        assertThatThrownBy(costo::activate).isInstanceOf(ConflictoException.class)
                .hasMessage("El costo fijo 'Alquiler' ya está activo");
    }
}
