package com.sanmartin.empanadas_backend.pedidos.internal.web;

import jakarta.validation.constraints.NotNull;

/**
 * One row of the order screen. Rows with 0 and 0 are ignored; the same product twice adds up.
 *
 * @param horno to the oven, ≥ 0
 * @param frita fried, ≥ 0
 */
public record LineaPedidoRequest(@NotNull Long productoId, @NotNull Integer horno, @NotNull Integer frita) { }
