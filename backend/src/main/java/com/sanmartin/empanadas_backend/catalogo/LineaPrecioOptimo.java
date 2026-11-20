package com.sanmartin.empanadas_backend.catalogo;

import jakarta.validation.constraints.NotNull;

/**
 * One product of a priced order. Centavos.
 *
 * @param cantidad        all its empanadas in the order
 * @param sueltas         how many are charged by unit (the rest went into combos)
 * @param precioUnidad    unit price of its tarifa
 * @param subtotalSueltas sueltas × precioUnidad
 */
public record LineaPrecioOptimo(@NotNull Long productoId, @NotNull Long tarifaId, @NotNull Integer cantidad,
                                @NotNull Integer sueltas, @NotNull Long precioUnidad, @NotNull Long subtotalSueltas) { }
