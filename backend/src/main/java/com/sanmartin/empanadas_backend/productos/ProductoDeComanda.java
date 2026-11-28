package com.sanmartin.empanadas_backend.productos;

import jakarta.validation.constraints.NotNull;

/**
 * One row of the printed comanda, as other modules see it (pedidos S13).
 *
 * @param nombreCorto what the comanda prints: the product's short name, or its full name when it has none
 * @param orden       position in the comanda, 1..n without gaps
 */
public record ProductoDeComanda(@NotNull Long id,
                                @NotNull String nombre,
                                @NotNull String nombreCorto,
                                @NotNull Integer orden) { }
