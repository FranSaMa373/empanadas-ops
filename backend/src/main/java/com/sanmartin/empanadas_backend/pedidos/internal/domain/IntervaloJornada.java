package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * One stretch of a day the shop takes orders for (S15), e.g. 12:00–14:00. Checked by
 * {@link JornadaSemanal}, which knows the day for its messages. Pickup is allowed at both ends: a
 * slot equal to {@code hasta} is offered, like the old "≤ cierre" rule.
 */
public record IntervaloJornada(LocalTime desde, LocalTime hasta) {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    /** desde ≤ hora ≤ hasta. */
    public boolean admite(LocalTime hora) {
        return !hora.isBefore(desde) && !hora.isAfter(hasta);
    }

    /** "de 12:00 a 14:00". */
    public String texto() {
        return "de %s a %s".formatted(desde.format(HH_MM), hasta.format(HH_MM));
    }
}
