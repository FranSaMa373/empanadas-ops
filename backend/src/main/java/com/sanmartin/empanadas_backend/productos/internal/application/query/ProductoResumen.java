package com.sanmartin.empanadas_backend.productos.internal.application.query;

import com.sanmartin.empanadas_backend.productos.internal.domain.EstadoCosto;
import jakarta.validation.constraints.NotNull;

/**
 * One row of the products list.
 *
 * @param costoCentavos direct cost of one empanada; null unless estadoCosto is COMPLETO
 */
public record ProductoResumen(@NotNull Long id,
                              @NotNull String nombre,
                              @NotNull Boolean activo,
                              @NotNull Integer cantidadIngredientes,
                              @NotNull EstadoCosto estadoCosto,
                              Long costoCentavos,
                              @NotNull Integer insumosSinCosto) { }
