package com.sanmartin.empanadas_backend.catalogo.internal.application.query;

import com.sanmartin.empanadas_backend.catalogo.internal.domain.MargenFormatos;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.RangoMargen;
import com.sanmartin.empanadas_backend.productos.EstadoCosto;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Contribution margins (price − empanada cost) of active products and combos. Not the net profit:
 * fixed costs depend on sales volume and belong to break-even.
 */
public record MargenesCatalogo(@NotNull List<MargenProducto> productos, @NotNull List<MargenCombo> combos) {

    /**
     * @param precioUnidad null while the tarifa has no price
     * @param costoUnidad  null unless estadoCosto is COMPLETO
     * @param margen       null without price or without complete cost
     */
    public record MargenProducto(@NotNull Long productoId, @NotNull String nombre, @NotNull Long tarifaId,
                           @NotNull String tarifaNombre, Long precioUnidad, @NotNull EstadoCosto estadoCosto,
                           Long costoUnidad, MargenFormatos margen) { }

    /**
     * @param productosAdmitidos active products whose tarifa the combo admits
     * @param productosSinCosto  how many of them have no complete cost (then there is no range)
     * @param rango              null without products or with any product without cost
     */
    public record MargenCombo(@NotNull Long comboId, @NotNull String nombre, @NotNull Integer cantidad, @NotNull Long precio,
                        @NotNull Integer productosAdmitidos, @NotNull Integer productosSinCosto, RangoMargen rango) { }
}
