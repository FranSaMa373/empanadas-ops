package com.sanmartin.empanadas_backend.catalogo;

import jakarta.validation.constraints.NotNull;

/** How many empanadas of one product an order has. */
public record CantidadProducto(@NotNull Long productoId, @NotNull Integer cantidad) { }
