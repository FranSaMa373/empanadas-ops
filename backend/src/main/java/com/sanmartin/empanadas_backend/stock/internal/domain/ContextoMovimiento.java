package com.sanmartin.empanadas_backend.stock.internal.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Why, by whom and when a stock changes: everything a movement records besides the quantities,
 * which the {@link Stock} decides.
 *
 * @param motivo optional free text; blank is stored as null
 */
public record ContextoMovimiento(OrigenMovimiento origen, Referencia referencia, String motivo, Long usuarioId,
                                 Instant instante) {

    public ContextoMovimiento {
        Objects.requireNonNull(origen);
        Objects.requireNonNull(referencia);
        Objects.requireNonNull(usuarioId);
        Objects.requireNonNull(instante);
        motivo = (motivo == null || motivo.isBlank()) ? null : motivo.strip();
    }

    /** The same context pointing somewhere else (a supply spent by a batch points to the batch). */
    public ContextoMovimiento con(Referencia otra) {
        return new ContextoMovimiento(origen, otra, motivo, usuarioId, instante);
    }
}
