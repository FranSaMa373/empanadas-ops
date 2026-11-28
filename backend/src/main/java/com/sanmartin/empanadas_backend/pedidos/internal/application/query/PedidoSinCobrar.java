package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import jakarta.validation.constraints.NotNull;

/** An order of the day not cancelled and not paid: a warning at the cash close. Centavos. */
public record PedidoSinCobrar(@NotNull Long id, @NotNull Integer numero, String nombre, @NotNull EstadoPedido estado,
                              @NotNull Long total) { }
