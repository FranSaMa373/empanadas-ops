package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

import java.time.LocalDate;

/**
 * Filters of the purchases list. Every field is optional: null means "no filter".
 *
 * @param texto  what the person typed; matched against the supplier and the supply names
 * @param estado null is treated as {@link EstadoCompra#VIGENTES}
 */
public record FiltrosCompra(String texto, EstadoCompra estado, LocalDate desde, LocalDate hasta) {

    public static FiltrosCompra ninguno() {
        return new FiltrosCompra(null, null, null, null);
    }

    public Boolean anulada() {
        return (estado == null ? EstadoCompra.VIGENTES : estado).comoAnulada();
    }
}
