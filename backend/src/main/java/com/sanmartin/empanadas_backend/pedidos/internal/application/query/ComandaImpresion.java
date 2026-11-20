package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Everything a printed comanda needs (S2): the order and its full grid. */
public record ComandaImpresion(@NotNull PedidoVista pedido, @NotNull List<FilaComanda> grilla) { }
