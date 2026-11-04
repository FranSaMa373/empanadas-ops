package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CodigoCompra;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Filters of the purchases list. Every field is optional: null means "no filter".
 *
 * @param texto  what the person typed: a purchase code ("CO-12", "12") matches that code exactly;
 *               anything else is matched against the supplier and the supply names
 * @param estado null is treated as {@link EstadoCompra#VIGENTES}
 */
public record FiltrosCompra(String texto, EstadoCompra estado, LocalDate desde, LocalDate hasta) {

    public static FiltrosCompra ninguno() {
        return new FiltrosCompra(null, null, null, null);
    }

    /** The code the text names, if the whole text is one (see {@link CodigoCompra#parse}). */
    public Optional<CodigoCompra> codigo() {
        return CodigoCompra.parse(texto);
    }

    public Boolean anulada() {
        return (estado == null ? EstadoCompra.VIGENTES : estado).comoAnulada();
    }
}
