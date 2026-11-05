package com.sanmartin.empanadas_backend.stock.internal.domain;

/** Direction of a movement as the user reads it; the sign of the quantity says the same for INGRESO/EGRESO. */
public enum TipoMovimiento {
    INGRESO,
    EGRESO,
    /** A count typed by the user: the quantity is the signed difference with the previous balance. */
    AJUSTE
}
