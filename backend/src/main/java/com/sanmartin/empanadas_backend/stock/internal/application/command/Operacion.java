package com.sanmartin.empanadas_backend.stock.internal.application.command;

/**
 * What the user chose to do with an item. Not the stored {@code TipoMovimiento}: an AJUSTE is
 * recorded as an INGRESO or an EGRESO, depending on whether the count is above or below the stock.
 */
public enum Operacion {
    INGRESO,
    EGRESO,
    /** Set the stock to the number counted. */
    AJUSTE
}
