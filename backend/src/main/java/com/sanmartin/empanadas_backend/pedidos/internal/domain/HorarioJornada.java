package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The shop's opening hours (P1, minimal): they give the 15-minute pickup slots, like the wall with
 * the times every 15 minutes. "una hora anterior no es ni opcion" (L13): a slot must be after now.
 * Both ends on a 15-minute mark, the same day (D1: nights past midnight are not handled).
 */
public record HorarioJornada(LocalTime apertura, LocalTime cierre) {

    public static final HorarioJornada POR_DEFECTO = new HorarioJornada(LocalTime.of(19, 0), LocalTime.of(23, 0));
    public static final int MINUTOS_POR_TURNO = 15;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    public HorarioJornada {
        if (apertura == null || cierre == null) {
            throw new DatoInvalidoException("Faltan la apertura y el cierre");
        }
        if (!esTurno(apertura) || !esTurno(cierre)) {
            throw new DatoInvalidoException("La apertura y el cierre tienen que ser en horas cada 15 minutos");
        }
        if (!apertura.isBefore(cierre)) {
            throw new DatoInvalidoException("La apertura tiene que ser antes del cierre");
        }
    }

    /**
     * The pickup times the screen offers: every 15-minute mark strictly after {@code ahora}, up to the
     * closing. Before opening they start at the next mark (a call at 18:50 can ask for 19:00).
     */
    public List<LocalTime> horariosDisponibles(LocalTime ahora) {
        List<LocalTime> horarios = new ArrayList<>();
        int minutos = ahora.getHour() * 60 + ahora.getMinute();
        int siguiente = (minutos / MINUTOS_POR_TURNO + 1) * MINUTOS_POR_TURNO;
        int hasta = cierre.getHour() * 60 + cierre.getMinute();
        for (int m = siguiente; m <= hasta; m += MINUTOS_POR_TURNO) {
            horarios.add(LocalTime.of(m / 60, m % 60));
        }
        return horarios;
    }

    /** @param retiraA null = Mostrador (now), always valid */
    public void validarRetiro(LocalTime retiraA, LocalTime ahora) {
        if (retiraA == null) {
            return;
        }
        if (!esTurno(retiraA)) {
            throw new DatoInvalidoException("La hora de retiro tiene que ser cada 15 minutos (por ejemplo 20:15)");
        }
        if (!retiraA.isAfter(ahora)) {
            throw new DatoInvalidoException("La hora de retiro ya pasó: elegí una después de las %s"
                    .formatted(ahora.format(HH_MM)));
        }
        if (retiraA.isAfter(cierre)) {
            throw new DatoInvalidoException("La hora de retiro tiene que ser hasta el cierre (%s)"
                    .formatted(cierre.format(HH_MM)));
        }
    }

    private static boolean esTurno(LocalTime hora) {
        return hora.getSecond() == 0 && hora.getNano() == 0 && hora.getMinute() % MINUTOS_POR_TURNO == 0;
    }
}
