package com.sanmartin.empanadas_backend.catalogo.internal.application.query;

import com.sanmartin.empanadas_backend.catalogo.ComboAplicado;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * The price of a set of empanadas, in centavos.
 *
 * @param total          with the chosen combo, or the cheapest mix of active combos when none was chosen
 * @param totalSinCombo  what the same empanadas cost by unit
 * @param comboId        the combo chosen by the caller; null when none was chosen (combos may still apply)
 * @param combos         combos charged in {@code total}: the chosen one, or the ones applied automatically
 * @param limiteSuperado the order was too big to search combos and was priced by unit
 */
public record Cotizacion(@NotNull Long total, @NotNull Long totalSinCombo, Long comboId, String comboNombre,
                         @NotNull List<LineaCotizada> lineas, List<ComboAplicado> combos, Boolean limiteSuperado) {

    public record LineaCotizada(@NotNull Long productoId, @NotNull String nombre, @NotNull String tarifaNombre,
                        @NotNull Integer cantidad, @NotNull Long precioUnidad, @NotNull Long subtotal) { }
}
