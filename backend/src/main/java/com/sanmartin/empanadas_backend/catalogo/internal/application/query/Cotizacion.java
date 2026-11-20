package com.sanmartin.empanadas_backend.catalogo.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * The price of a set of empanadas, in centavos.
 *
 * @param totalSinCombo what the same empanadas cost by unit (equals total without combo)
 * @param comboId       null when no combo was chosen
 */
public record Cotizacion(@NotNull Long total, @NotNull Long totalSinCombo, Long comboId, String comboNombre,
                         @NotNull List<LineaCotizada> lineas) {

    public record LineaCotizada(@NotNull Long productoId, @NotNull String nombre, @NotNull String tarifaNombre,
                        @NotNull Integer cantidad, @NotNull Long precioUnidad, @NotNull Long subtotal) { }
}
