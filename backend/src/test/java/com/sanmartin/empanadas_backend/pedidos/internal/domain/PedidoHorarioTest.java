package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** P1 (opening hours), L13 (past times are not options) and D1 (business day). */
class PedidoHorarioTest {

    private static final HorarioJornada JORNADA = new HorarioJornada(LocalTime.of(19, 0), LocalTime.of(23, 0));

    @Test
    void por_defecto_19_a_23() {
        assertThat(HorarioJornada.POR_DEFECTO).isEqualTo(JORNADA);
    }

    @Test
    void los_horarios_son_cada_15_minutos_desde_el_siguiente_a_ahora_hasta_el_cierre() {
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(20, 2)))
                .startsWith(LocalTime.of(20, 15), LocalTime.of(20, 30))
                .endsWith(LocalTime.of(22, 45), LocalTime.of(23, 0))
                .hasSize(12);
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(21, 40))).first().isEqualTo(LocalTime.of(21, 45));
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(21, 45)))
                .as("a slot equal to now already passed").first().isEqualTo(LocalTime.of(22, 0));
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(23, 0))).isEmpty();
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(18, 50))).first().isEqualTo(LocalTime.of(19, 0));
    }

    @Test
    void antes_de_abrir_los_horarios_empiezan_en_la_apertura() {
        // S11 (L12): "Si son las 12 aparecen a partir de las 12, en vez de a partir del horario de apertura"
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(12, 0)))
                .startsWith(LocalTime.of(19, 0), LocalTime.of(19, 15))
                .endsWith(LocalTime.of(23, 0))
                .hasSize(17);
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(0, 0))).first().isEqualTo(LocalTime.of(19, 0));
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(18, 45))).first().isEqualTo(LocalTime.of(19, 0));
        assertThat(JORNADA.horariosDisponibles(LocalTime.of(19, 0)))
                .as("at opening the opening slot itself already passed").first().isEqualTo(LocalTime.of(19, 15));
    }

    @Test
    void antes_de_la_apertura_no_se_puede_retirar() {
        LocalTime mediodia = LocalTime.of(12, 0);
        assertThatCode(() -> JORNADA.validarRetiro(LocalTime.of(19, 0), mediodia)).doesNotThrowAnyException();
        assertThatCode(() -> JORNADA.validarRetiro(null, mediodia)).as("Mostrador").doesNotThrowAnyException();

        assertThatThrownBy(() -> JORNADA.validarRetiro(LocalTime.of(12, 15), mediodia))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro tiene que ser desde la apertura (19:00)");
        assertThatThrownBy(() -> JORNADA.validarRetiro(LocalTime.of(18, 45), mediodia))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro tiene que ser desde la apertura (19:00)");
    }

    @Test
    void retiro_valido_estrictamente_despues_de_ahora_y_hasta_el_cierre() {
        LocalTime ahora = LocalTime.of(20, 2);
        assertThatCode(() -> JORNADA.validarRetiro(null, ahora)).as("Mostrador").doesNotThrowAnyException();
        assertThatCode(() -> JORNADA.validarRetiro(LocalTime.of(20, 15), ahora)).doesNotThrowAnyException();
        assertThatCode(() -> JORNADA.validarRetiro(LocalTime.of(23, 0), ahora)).doesNotThrowAnyException();

        assertThatThrownBy(() -> JORNADA.validarRetiro(LocalTime.of(20, 0), ahora))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro ya pasó: elegí una después de las 20:02");
        assertThatThrownBy(() -> JORNADA.validarRetiro(LocalTime.of(20, 15), LocalTime.of(20, 15)))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro ya pasó: elegí una después de las 20:15");
        assertThatThrownBy(() -> JORNADA.validarRetiro(LocalTime.of(23, 15), ahora))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro tiene que ser hasta el cierre (23:00)");
        assertThatThrownBy(() -> JORNADA.validarRetiro(LocalTime.of(20, 20), ahora))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro tiene que ser cada 15 minutos (por ejemplo 20:15)");
        assertThatThrownBy(() -> JORNADA.validarRetiro(LocalTime.of(20, 15, 30), ahora))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro tiene que ser cada 15 minutos (por ejemplo 20:15)");
    }

    @Test
    void la_jornada_abre_antes_de_cerrar_en_horas_de_15_minutos() {
        assertThatThrownBy(() -> new HorarioJornada(LocalTime.of(23, 0), LocalTime.of(19, 0)))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La apertura tiene que ser antes del cierre");
        assertThatThrownBy(() -> new HorarioJornada(LocalTime.of(19, 0), LocalTime.of(19, 0)))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La apertura tiene que ser antes del cierre");
        assertThatThrownBy(() -> new HorarioJornada(LocalTime.of(19, 10), LocalTime.of(23, 0)))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La apertura y el cierre tienen que ser en horas cada 15 minutos");
        assertThatThrownBy(() -> new HorarioJornada(null, LocalTime.of(23, 0)))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("Faltan la apertura y el cierre");
    }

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
