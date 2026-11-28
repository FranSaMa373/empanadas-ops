package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import jakarta.validation.constraints.NotNull;

/** How many orders of the day are in a state. */
public record CantidadPorEstado(@NotNull EstadoPedido estado, @NotNull Integer cantidad) { }
