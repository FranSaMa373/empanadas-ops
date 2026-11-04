package com.sanmartin.empanadas_backend.productos.internal.web;

import jakarta.validation.constraints.NotNull;

/** @param version the version the client read (ProductoDetalle.version); a stale one is a 409 */
public record RenombrarProductoRequest(@NotNull String nombre, @NotNull Long version) { }
