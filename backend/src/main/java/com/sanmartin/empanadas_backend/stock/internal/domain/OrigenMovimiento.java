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
    /** Empanadas out because an order was taken (S3; before ajustes-pedidos, printed); points to the order. */
    PEDIDO,
    /**
     * Empanadas in because an order asked for more than the stock (S3): the shortfall was made on
     * the spot. Spends the recipe's supplies without blocking (a short supply is first topped up,
     * see {@link #AGREGADO_PEDIDO}); a product without recipe enters without supplies. Not
     * PRODUCCION: it points to the order. Never undone by a cancellation (D2).
     */
    PRODUCCION_PEDIDO,
    /** Empanadas back in because a taken order was cancelled (D2); points to the order. */
    CANCELACION_PEDIDO,
    /**
     * Supply in because an order's production needed more than its stock: exactly the missing
     * quantity, valued at the supply's last price (null when never bought). Linked to the batch
     * by loteId, like the CONSUMO_PRODUCCION that spends it right after. Not a purchase.
     */
    AGREGADO_PEDIDO
}
