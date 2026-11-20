package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import jakarta.validation.constraints.NotNull;

/**
 * Contribution margin (price − direct cost) of each format, in centavos. Fixed costs are not here:
 * they depend on how much is sold (break-even, another feature).
 */
public record MargenFormatos(@NotNull Long unidad, @NotNull Long mediaDocena, @NotNull Long docena) {

    /** Null when there is no price or no complete cost: a margin over a partial cost would lie. */
    public static MargenFormatos de(Long precioUnidad, Long costoUnidad) {
        if (precioUnidad == null || costoUnidad == null) {
            return null;
        }
        long unidad = precioUnidad - costoUnidad;
        return new MargenFormatos(unidad, Math.multiplyExact(unidad, 6), Math.multiplyExact(unidad, 12));
    }
}
