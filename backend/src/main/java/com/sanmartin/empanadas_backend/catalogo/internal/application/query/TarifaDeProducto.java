package com.sanmartin.empanadas_backend.catalogo.internal.application.query;

import jakarta.validation.constraints.NotNull;

public record TarifaDeProducto(@NotNull Long productoId, @NotNull Long tarifaId, @NotNull String tarifaNombre) { }
