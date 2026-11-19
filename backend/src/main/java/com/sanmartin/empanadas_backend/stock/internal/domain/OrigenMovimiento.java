package com.sanmartin.empanadas_backend.stock.internal.domain;

/** Why a movement exists. */
public enum OrigenMovimiento {
    COMPRA,
    ANULACION_COMPRA,
    /** Net difference per supply between a corrected purchase and its replacement. */
    CORRECCION_COMPRA,
    EGRESO_MANUAL,
    AJUSTE,
    /** Empanadas in, made with the current supplies ("Usar insumos actuales" checked). */
    PRODUCCION,
    /** Empanadas in without touching supplies (checkbox unchecked). */
    INGRESO_MANUAL,
    /** Supply out because of a PRODUCCION; linked to it by loteId. */
    CONSUMO_PRODUCCION
}
