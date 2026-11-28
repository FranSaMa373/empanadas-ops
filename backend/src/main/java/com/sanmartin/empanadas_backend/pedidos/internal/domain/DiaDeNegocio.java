package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.config.ClockConfig;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/**
 * Business day and time in Argentina (D1). A night that goes past midnight belongs to the next
 * day: not handled yet (the draft closing is 23:00).
 */
public final class DiaDeNegocio {

    private DiaDeNegocio() { }

    public static LocalDate fecha(Instant instante) {
        return instante.atZone(ClockConfig.ZONA_NEGOCIO).toLocalDate();
    }

    /** To the minute, like the clock of the order screen. */
    public static LocalTime hora(Instant instante) {
        return instante.atZone(ClockConfig.ZONA_NEGOCIO).toLocalTime().truncatedTo(ChronoUnit.MINUTES);
    }

    public static LocalTime horaExacta(Instant instante) {
        return instante.atZone(ClockConfig.ZONA_NEGOCIO).toLocalTime();
    }
}
