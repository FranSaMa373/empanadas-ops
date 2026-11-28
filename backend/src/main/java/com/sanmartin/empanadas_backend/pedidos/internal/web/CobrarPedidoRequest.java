package com.sanmartin.empanadas_backend.pedidos.internal.web;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.MedioPago;
import jakarta.validation.constraints.NotNull;

public record CobrarPedidoRequest(@NotNull MedioPago medio) { }
