package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

/**
 * A row of the order screen (S1, S13): an active product in the comanda's order.
 *
 * @param nombreCorto its short name, or its name when it has none
 * @param orden       1..n
 */
public record ProductoTomaPedido(@NotNull Long id, @NotNull String nombre, @NotNull String nombreCorto,
                                 @NotNull Integer orden) { }
