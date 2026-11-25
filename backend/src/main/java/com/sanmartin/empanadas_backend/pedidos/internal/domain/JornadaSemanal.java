package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The shop's opening hours for the week (S15, replaces P1's single opening/closing): each weekday
 * has zero or more intervals on 5-minute marks (S13 of ajustes-pedidos, was 15), non-overlapping
 * (they may touch), within the same day (D1: nights past midnight are not handled). They give the
 * pickup slots of the order screen, the check of a pickup time and "días que abre" (days with at
 * least one interval).
 */
public final class JornadaSemanal {

    public static final int MINUTOS_POR_TURNO = 5;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final Map<DiaSemana, List<IntervaloJornada>> dias;

    private JornadaSemanal(Map<DiaSemana, List<IntervaloJornada>> dias) {
        this.dias = dias;
    }

    /** The week the owner sends: the 7 days once each, every interval checked. */
    public static JornadaSemanal semana(List<DiaJornada> semana) {
        if (semana == null) {
            throw new DatoInvalidoException("Falta la jornada de la semana");
        }
        Map<DiaSemana, List<IntervaloJornada>> porDia = new EnumMap<>(DiaSemana.class);
        for (DiaJornada d : semana) {
            if (d == null || d.dia() == null) {
                throw new DatoInvalidoException("A una fila de la jornada le falta el día");
            }
            if (porDia.containsKey(d.dia())) {
                throw new DatoInvalidoException("El %s está repetido".formatted(minuscula(d.dia())));
            }
            porDia.put(d.dia(), d.intervalos() == null ? List.of() : d.intervalos());
        }
        for (DiaSemana dia : DiaSemana.values()) {
            if (!porDia.containsKey(dia)) {
                throw new DatoInvalidoException("Falta el %s: mandá los 7 días de la semana".formatted(minuscula(dia)));
            }
        }
        return deGuardada(porDia);
    }

    /** As stored: a day that is absent is closed. Checked like {@link #semana}. */
    public static JornadaSemanal deGuardada(Map<DiaSemana, List<IntervaloJornada>> guardada) {
        Map<DiaSemana, List<IntervaloJornada>> dias = new EnumMap<>(DiaSemana.class);
        for (DiaSemana dia : DiaSemana.values()) {
            dias.put(dia, validar(dia, guardada.getOrDefault(dia, List.of())));
        }
        return new JornadaSemanal(dias);
    }

    /** Lunes to Domingo, each with its intervals sorted. */
    public List<DiaJornada> dias() {
        return dias.entrySet().stream().map(e -> new DiaJornada(e.getKey(), e.getValue())).toList();
    }

    public List<IntervaloJornada> intervalos(DiaSemana dia) {
        return dias.get(dia);
    }

    /** "Días que abre": the days with at least one interval (0–7). */
    public int diasQueAbre() {
        return (int) dias.values().stream().filter(i -> !i.isEmpty()).count();
    }

    /**
     * The pickup times the screen offers on {@code dia}: every 5-minute mark inside its intervals
     * (both ends included) strictly after {@code ahora}. A closed day has none (only Mostrador).
     */
    public List<LocalTime> horariosDisponibles(DiaSemana dia, LocalTime ahora) {
        TreeSet<LocalTime> horarios = new TreeSet<>();
        int despuesDe = ahora.toSecondOfDay();
        for (IntervaloJornada i : dias.get(dia)) {
            for (int m = minutos(i.desde()); m <= minutos(i.hasta()); m += MINUTOS_POR_TURNO) {
                if (m * 60 > despuesDe) {
                    horarios.add(LocalTime.of(m / 60, m % 60));
                }
            }
        }
        return List.copyOf(horarios);
    }

    /** @param retiraA null = Mostrador (now), always valid, even on a closed day */
    public void validarRetiro(DiaSemana dia, LocalTime retiraA, LocalTime ahora) {
        if (retiraA == null) {
            return;
        }
        if (!esTurno(retiraA)) {
            throw new DatoInvalidoException("La hora de retiro tiene que ser cada 5 minutos (por ejemplo 20:05)");
        }
        if (!retiraA.isAfter(ahora)) {
            throw new DatoInvalidoException("La hora de retiro ya pasó: elegí una después de las %s"
                    .formatted(ahora.format(HH_MM)));
        }
        List<IntervaloJornada> hoy = dias.get(dia);
        if (hoy.stream().noneMatch(i -> i.admite(retiraA))) {
            throw new DatoInvalidoException("A esa hora no se toman pedidos: " + (hoy.isEmpty()
                    ? "hoy no se atiende (solo Mostrador)"
                    : "hoy se atiende " + enumerar(hoy.stream().map(IntervaloJornada::texto).toList())));
        }
    }

    // ---------- helpers ----------

    private static List<IntervaloJornada> validar(DiaSemana dia, List<IntervaloJornada> intervalos) {
        List<IntervaloJornada> ordenados = new ArrayList<>();
        for (IntervaloJornada i : intervalos) {
            if (i == null || i.desde() == null || i.hasta() == null) {
                throw new DatoInvalidoException("%s: a un horario le falta el desde o el hasta".formatted(dia.nombre()));
            }
            for (LocalTime extremo : List.of(i.desde(), i.hasta())) {
                if (!esTurno(extremo)) {
                    throw new DatoInvalidoException("%s: los horarios tienen que ser cada 5 minutos (%s no lo es)"
                            .formatted(dia.nombre(), extremo));
                }
            }
            if (!i.desde().isBefore(i.hasta())) {
                throw new DatoInvalidoException("%s: el horario %s tiene que empezar antes de terminar"
                        .formatted(dia.nombre(), i.texto()));
            }
            ordenados.add(i);
        }
        ordenados.sort(Comparator.comparing(IntervaloJornada::desde));
        for (int k = 1; k < ordenados.size(); k++) {
            IntervaloJornada antes = ordenados.get(k - 1);
            IntervaloJornada despues = ordenados.get(k);
            if (despues.desde().isBefore(antes.hasta())) {
                throw new DatoInvalidoException("%s: los horarios %s y %s se superponen"
                        .formatted(dia.nombre(), antes.texto(), despues.texto()));
            }
        }
        return List.copyOf(ordenados);
    }

    /** "a", "a y b", "a, b y c". */
    private static String enumerar(List<String> partes) {
        if (partes.size() == 1) {
            return partes.getFirst();
        }
        return String.join(", ", partes.subList(0, partes.size() - 1)) + " y " + partes.getLast();
    }

    private static String minuscula(DiaSemana dia) {
        return dia.nombre().toLowerCase(java.util.Locale.ROOT);
    }

    private static int minutos(LocalTime hora) {
        return hora.getHour() * 60 + hora.getMinute();
    }

    private static boolean esTurno(LocalTime hora) {
        return hora.getSecond() == 0 && hora.getNano() == 0 && hora.getMinute() % MINUTOS_POR_TURNO == 0;
    }
}
