package com.sanmartin.empanadas_backend.stock.internal.domain;

/**
 * What happened to the stock: it went up or down. Why it happened is the {@link OrigenMovimiento}
 * (an adjustment is an INGRESO or an EGRESO depending on the count, with origin AJUSTE).
 */
public enum TipoMovimiento {
    INGRESO,
    EGRESO
}
