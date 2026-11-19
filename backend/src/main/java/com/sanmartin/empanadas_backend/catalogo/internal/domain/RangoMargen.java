package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import jakarta.validation.constraints.NotNull;

import java.util.Collection;
import java.util.Objects;

/**
 * Contribution margin of a combo before knowing its flavours: from all of them being the most
 * expensive to make (minimo) to all being the cheapest (maximo). The real one comes from sales.
 */
public record RangoMargen(@NotNull Long minimo, @NotNull Long maximo) {

    /**
     * @param costosUnidad cost per empanada of every product the combo admits; a null entry = unknown cost
     * @return null without products or with any unknown cost
     */
    public static RangoMargen de(long precio, int cantidad, Collection<Long> costosUnidad) {
        if (costosUnidad.isEmpty() || costosUnidad.stream().anyMatch(Objects::isNull)) {
            return null;
        }
        long masCaro = costosUnidad.stream().mapToLong(Long::longValue).max().orElseThrow();
        long masBarato = costosUnidad.stream().mapToLong(Long::longValue).min().orElseThrow();
        return new RangoMargen(precio - Math.multiplyExact(cantidad, masCaro),
                precio - Math.multiplyExact(cantidad, masBarato));
    }
}
