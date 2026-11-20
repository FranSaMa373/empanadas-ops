package com.sanmartin.empanadas_backend.finanzas.internal.domain;

/** Kind of fixed cost; the order is the one totals per category are shown in. */
public enum CategoriaCosto {
    SERVICIOS,
    ALQUILER,
    /** One line per employee with their amount and frequency (no employee file yet). */
    SUELDOS,
    MANTENIMIENTO,
    PUBLICIDAD,
    IMPUESTOS,
    OTROS
}
