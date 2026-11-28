package com.sanmartin.empanadas_backend.productos.internal.application.query;

import com.sanmartin.empanadas_backend.productos.EstadoCosto;
import jakarta.validation.constraints.NotNull;

/**
 * One row of the products list.
 *
 * @param nombreCorto   abbreviation printed in the comanda; null = the comanda prints the name
 * @param ordenComanda  position of the product in the comanda, from 1
 * @param costoCentavos direct cost of one empanada; null unless estadoCosto is COMPLETO
 */
public record ProductoResumen(@NotNull Long id,
                              @NotNull String nombre,
                              String nombreCorto,
                              @NotNull Integer ordenComanda,
                              @NotNull Boolean activo,
                              @NotNull Integer cantidadIngredientes,
                              @NotNull EstadoCosto estadoCosto,
                              Long costoCentavos,
                              @NotNull Integer insumosSinCosto) { }
