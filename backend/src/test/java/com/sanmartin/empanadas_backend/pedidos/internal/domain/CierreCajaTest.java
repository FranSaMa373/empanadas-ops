package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S7: counted against expected, the difference stored. */
class CierreCajaTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 20);

    @Test
    void la_diferencia_es_lo_contado_menos_lo_esperado() {
        CierreCaja c = new CierreCaja(HOY, 500_000L, 200_000L, 480_000L, 210_000L, "  faltó un MP ", 3L);
        assertThat(c.getDiferenciaMp()).isEqualTo(-20_000L);
        assertThat(c.getDiferenciaEfectivo()).isEqualTo(10_000L);
        assertThat(c.diferenciaTotal()).isEqualTo(-10_000L);
        assertThat(c.getNota()).isEqualTo("faltó un MP");
        assertThat(new CierreCaja(HOY, 0L, 0L, 0L, 0L, " ", 3L).getNota()).isNull();
    }

    @Test
    void los_montos_contados_no_pueden_ser_negativos_ni_faltar() {
        assertThatThrownBy(() -> new CierreCaja(HOY, 0L, 0L, -1L, 0L, null, 3L))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("Los montos contados no pueden ser negativos");
        assertThatThrownBy(() -> new CierreCaja(HOY, 0L, 0L, 0L, null, null, 3L))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("Faltan los montos contados");
        assertThatThrownBy(() -> new CierreCaja(HOY, 0L, 0L, 0L, 0L, "x".repeat(501), 3L))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La nota puede tener hasta 500 caracteres");
    }
}
