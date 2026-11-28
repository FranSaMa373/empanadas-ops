package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S15: the week's opening hours, per day and in intervals; pickup slots and checks follow today's. */
class JornadaSemanalTest {

    private static LocalTime t(String hhmm) {
        return LocalTime.parse(hhmm);
    }

    private static IntervaloJornada de(String desde, String hasta) {
        return new IntervaloJornada(t(desde), t(hasta));
    }

    /** Every day 19:00–23:00 except the ones given. */
    private static JornadaSemanal semana(Map<DiaSemana, List<IntervaloJornada>> cambios) {
        List<DiaJornada> dias = new ArrayList<>();
        for (DiaSemana d : DiaSemana.values()) {
            dias.add(new DiaJornada(d, cambios.getOrDefault(d, List.of(de("19:00", "23:00")))));
        }
        return JornadaSemanal.semana(dias);
    }

    /** Every 5-minute mark from {@code desde} to {@code hasta}, both included. */
    private static List<LocalTime> cada5(String desde, String hasta) {
        List<LocalTime> marcas = new ArrayList<>();
        for (LocalTime m = t(desde); !m.isAfter(t(hasta)); m = m.plusMinutes(5)) {
            marcas.add(m);
        }
        return marcas;
    }

    private static final JornadaSemanal MARTES_PARTIDO = semana(Map.of(
            DiaSemana.MARTES, List.of(de("19:00", "22:00"), de("12:00", "14:00")),
            DiaSemana.LUNES, List.of()));

    // ---------- validation ----------

    @Test
    void los_intervalos_quedan_ordenados_y_los_dias_que_abre_son_los_que_tienen_alguno() {
        assertThat(MARTES_PARTIDO.intervalos(DiaSemana.MARTES))
                .containsExactly(de("12:00", "14:00"), de("19:00", "22:00"));
        assertThat(MARTES_PARTIDO.intervalos(DiaSemana.LUNES)).isEmpty();
        assertThat(MARTES_PARTIDO.diasQueAbre()).isEqualTo(6);
        assertThat(MARTES_PARTIDO.dias()).extracting(DiaJornada::dia).containsExactly(DiaSemana.values());
        assertThat(JornadaSemanal.deGuardada(Map.of()).diasQueAbre()).isZero();
        assertThat(JornadaSemanal.deGuardada(Map.of(DiaSemana.SABADO, List.of(de("10:00", "11:00")))).diasQueAbre())
                .isEqualTo(1);
    }

    @Test
    void los_intervalos_no_se_superponen_pero_pueden_tocarse() {
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.MARTES, List.of(de("12:00", "14:00"), de("13:00", "15:00")))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Martes: los horarios de 12:00 a 14:00 y de 13:00 a 15:00 se superponen");
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.JUEVES, List.of(de("19:00", "23:00"), de("20:00", "21:00")))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Jueves: los horarios de 19:00 a 23:00 y de 20:00 a 21:00 se superponen");
        assertThatCode(() -> semana(Map.of(DiaSemana.MARTES, List.of(de("12:00", "14:00"), de("14:00", "16:00")))))
                .doesNotThrowAnyException();
    }

    @Test
    void los_extremos_van_cada_5_minutos_y_el_desde_antes_del_hasta() {
        assertThatCode(() -> semana(Map.of(DiaSemana.MIERCOLES, List.of(de("12:05", "13:55")))))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.MIERCOLES, List.of(de("12:07", "14:00")))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Miércoles: los horarios tienen que ser cada 5 minutos (12:07 no lo es)");
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.MIERCOLES, List.of(
                new IntervaloJornada(t("12:00"), LocalTime.of(14, 0, 30))))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Miércoles: los horarios tienen que ser cada 5 minutos (14:00:30 no lo es)");
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.SABADO, List.of(de("14:00", "12:00")))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Sábado: el horario de 14:00 a 12:00 tiene que empezar antes de terminar");
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.DOMINGO, List.of(de("19:00", "19:00")))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Domingo: el horario de 19:00 a 19:00 tiene que empezar antes de terminar");
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.LUNES, List.of(new IntervaloJornada(null, t("12:00"))))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Lunes: a un horario le falta el desde o el hasta");
        assertThatThrownBy(() -> semana(Map.of(DiaSemana.LUNES, Arrays.asList((IntervaloJornada) null))))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Lunes: a un horario le falta el desde o el hasta");
    }

    @Test
    void la_semana_trae_los_7_dias_una_vez_cada_uno() {
        List<DiaJornada> sinJueves = new ArrayList<>(MARTES_PARTIDO.dias());
        sinJueves.removeIf(d -> d.dia() == DiaSemana.JUEVES);
        assertThatThrownBy(() -> JornadaSemanal.semana(sinJueves))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("Falta el jueves: mandá los 7 días de la semana");

        List<DiaJornada> repetido = new ArrayList<>(MARTES_PARTIDO.dias());
        repetido.add(new DiaJornada(DiaSemana.LUNES, List.of()));
        assertThatThrownBy(() -> JornadaSemanal.semana(repetido))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El lunes está repetido");

        List<DiaJornada> sinDia = new ArrayList<>(MARTES_PARTIDO.dias());
        sinDia.add(new DiaJornada(null, List.of()));
        assertThatThrownBy(() -> JornadaSemanal.semana(sinDia))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("A una fila de la jornada le falta el día");

        assertThatThrownBy(() -> JornadaSemanal.semana(null))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("Falta la jornada de la semana");
        assertThat(JornadaSemanal.semana(List.of(new DiaJornada(DiaSemana.LUNES, null),
                new DiaJornada(DiaSemana.MARTES, List.of()), new DiaJornada(DiaSemana.MIERCOLES, List.of()),
                new DiaJornada(DiaSemana.JUEVES, List.of()), new DiaJornada(DiaSemana.VIERNES, List.of()),
                new DiaJornada(DiaSemana.SABADO, List.of()), new DiaJornada(DiaSemana.DOMINGO, List.of())))
                .diasQueAbre()).as("no intervals = closed").isZero();
    }

    @Test
    void el_dia_de_la_semana_sale_del_de_java() {
        assertThat(DiaSemana.de(DayOfWeek.MONDAY)).isEqualTo(DiaSemana.LUNES);
        assertThat(DiaSemana.de(DayOfWeek.SUNDAY)).isEqualTo(DiaSemana.DOMINGO);
        assertThat(DiaSemana.MIERCOLES.numero()).isEqualTo(3);
        assertThat(DiaSemana.deNumero(6)).isEqualTo(DiaSemana.SABADO);
    }

    // ---------- pickup slots ----------

    @Test
    void los_turnos_cruzan_los_dos_intervalos_despues_de_ahora_hasta_cada_fin_incluido() {
        List<LocalTime> esperados = new ArrayList<>(cada5("13:25", "14:00"));
        esperados.addAll(cada5("19:00", "22:00"));
        assertThat(MARTES_PARTIDO.horariosDisponibles(DiaSemana.MARTES, t("13:20")))
                .as("every 5 minutes").containsExactlyElementsOf(esperados)
                .startsWith(t("13:25"), t("13:30"), t("13:35"));
        assertThat(MARTES_PARTIDO.horariosDisponibles(DiaSemana.MARTES, t("09:00")))
                .as("before opening they start at the first interval").first().isEqualTo(t("12:00"));
        assertThat(MARTES_PARTIDO.horariosDisponibles(DiaSemana.MARTES, t("15:00")))
                .as("between intervals they start at the next one").first().isEqualTo(t("19:00"));
        assertThat(MARTES_PARTIDO.horariosDisponibles(DiaSemana.MARTES, t("21:50")))
                .as("a slot equal to now already passed").containsExactly(t("21:55"), t("22:00"));
        assertThat(MARTES_PARTIDO.horariosDisponibles(DiaSemana.MARTES, t("21:57"))).containsExactly(t("22:00"));
        assertThat(MARTES_PARTIDO.horariosDisponibles(DiaSemana.MARTES, t("22:00"))).isEmpty();
    }

    @Test
    void intervalos_que_se_tocan_no_repiten_el_turno_y_un_dia_cerrado_no_tiene_turnos() {
        JornadaSemanal pegados = semana(Map.of(DiaSemana.MARTES, List.of(de("12:00", "12:30"), de("12:30", "13:00"))));
        assertThat(pegados.horariosDisponibles(DiaSemana.MARTES, t("11:00")))
                .containsExactlyElementsOf(cada5("12:00", "13:00"));
        assertThat(MARTES_PARTIDO.horariosDisponibles(DiaSemana.LUNES, t("00:00"))).isEmpty();
    }

    // ---------- checking a pickup time ----------

    @Test
    void retiro_dentro_de_los_intervalos_de_hoy_y_mostrador_siempre() {
        LocalTime ahora = t("13:20");
        for (String ok : List.of("13:25", "13:30", "13:55", "14:00", "19:00", "21:05", "22:00")) {
            assertThatCode(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MARTES, t(ok), ahora)).doesNotThrowAnyException();
        }
        assertThatCode(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MARTES, null, ahora)).doesNotThrowAnyException();
        assertThatCode(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.LUNES, null, ahora)).doesNotThrowAnyException();

        for (String fuera : List.of("14:05", "16:00", "18:55", "22:05")) {
            assertThatThrownBy(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MARTES, t(fuera), ahora))
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessage("A esa hora no se toman pedidos: hoy se atiende de 12:00 a 14:00 y de 19:00 a 22:00");
        }
        assertThatThrownBy(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MIERCOLES, t("18:00"), ahora))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("A esa hora no se toman pedidos: hoy se atiende de 19:00 a 23:00");
        assertThatThrownBy(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.LUNES, t("20:00"), ahora))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("A esa hora no se toman pedidos: hoy no se atiende (solo Mostrador)");

        JornadaSemanal tres = semana(Map.of(DiaSemana.MARTES,
                List.of(de("10:00", "11:00"), de("12:00", "14:00"), de("19:00", "22:00"))));
        assertThatThrownBy(() -> tres.validarRetiro(DiaSemana.MARTES, t("15:00"), ahora))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("A esa hora no se toman pedidos: hoy se atiende de 10:00 a 11:00, de 12:00 a 14:00 "
                        + "y de 19:00 a 22:00");
    }

    @Test
    void retiro_pasado_o_fuera_de_los_5_minutos_avisa() {
        assertThatThrownBy(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MARTES, t("13:15"), t("13:20")))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro ya pasó: elegí una después de las 13:20");
        assertThatThrownBy(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MARTES, t("13:30"), t("13:30")))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro ya pasó: elegí una después de las 13:30");
        for (String fueraDeMarca : List.of("13:42", "13:41", "13:44")) {
            assertThatThrownBy(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MARTES, t(fueraDeMarca), t("13:20")))
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessage("La hora de retiro tiene que ser cada 5 minutos (por ejemplo 20:05)");
        }
        assertThatThrownBy(() -> MARTES_PARTIDO.validarRetiro(DiaSemana.MARTES, LocalTime.of(13, 40, 30), t("13:20")))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La hora de retiro tiene que ser cada 5 minutos (por ejemplo 20:05)");
    }
}
