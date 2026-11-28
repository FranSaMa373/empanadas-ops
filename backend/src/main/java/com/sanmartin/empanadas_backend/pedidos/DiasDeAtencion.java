package com.sanmartin.empanadas_backend.pedidos;

/**
 * Public read port (S15): how many days a week the shop opens, derived from the week's opening
 * hours (the days with at least one interval). {@code finanzas} divides the weekly break-even by
 * it; the hours themselves stay inside {@code pedidos}, which gives the pickup slots from them.
 */
public interface DiasDeAtencion {

    /** 0–7: 0 when every day is closed. */
    int diasQueAbre();
}
