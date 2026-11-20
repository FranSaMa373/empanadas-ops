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
    /** Supply out because of a PRODUCCION or a PRODUCCION_PEDIDO; linked to it by loteId. */
    CONSUMO_PRODUCCION,
    /** Empanadas out because an order was printed (S3); points to the order. */
    PEDIDO,
    /**
     * Empanadas in because an order asked for more than the stock (S3): the shortfall was made on
     * the spot. Spends the recipe's supplies without blocking (they stop at 0); a product without
     * recipe enters without supplies. Not PRODUCCION: it points to the order, and its supplies
     * may have been floored. Never undone by a cancellation (D2).
     */
    PRODUCCION_PEDIDO,
    /** Empanadas back in because a printed order was cancelled (D2); points to the order. */
    CANCELACION_PEDIDO
}
