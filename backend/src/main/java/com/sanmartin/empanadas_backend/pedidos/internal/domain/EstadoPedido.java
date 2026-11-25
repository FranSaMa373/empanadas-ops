package com.sanmartin.empanadas_backend.pedidos.internal.domain;

/**
 * Where the order is in the kitchen (S4): TOMADO → EN_PREPARACION (when the comanda is printed) →
 * PARA_RETIRAR → RETIRADO. EN_CAMINO exists for a future delivery and nothing moves to it yet.
 * CANCELADO for mistakes (D2). Before RETIRADO and CANCELADO an order can go back one column
 * (S2, {@link Pedido#volver()}); once printed it moves forward again without printing
 * ({@link Pedido#preparar()}). The declaration order is the order the cash close lists them in.
 */
public enum EstadoPedido {
    TOMADO,
    EN_PREPARACION,
    EN_CAMINO,
    PARA_RETIRAR,
    RETIRADO,
    CANCELADO;

    /** Still in the night's work: not picked up nor cancelled. */
    public boolean activo() {
        return this != RETIRADO && this != CANCELADO;
    }
}
