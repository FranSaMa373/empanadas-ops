package com.sanmartin.empanadas_backend.pedidos.internal.web;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** The live price of the order screen. @param usarCombos null = true */
public record CotizarPedidoRequest(@NotNull List<LineaPedidoRequest> lineas, Boolean usarCombos) { }
