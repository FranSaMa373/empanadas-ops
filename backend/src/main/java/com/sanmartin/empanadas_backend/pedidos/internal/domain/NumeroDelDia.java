package com.sanmartin.empanadas_backend.pedidos.internal.domain;

/**
 * The order number printed on the comanda (S9): 1, 2, 3… within each business day (D1). The
 * persistence takes it under a row lock per day, so two orders taken at once never share one.
 */
public final class NumeroDelDia {

    private NumeroDelDia() { }

    /** @param ultimo the last number given that day, null when none */
    public static int siguiente(Integer ultimo) {
        return ultimo == null ? 1 : ultimo + 1;
    }
}
