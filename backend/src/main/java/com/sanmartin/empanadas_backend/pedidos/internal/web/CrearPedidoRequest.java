package com.sanmartin.empanadas_backend.pedidos.internal.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.List;

/**
 * A new order from the order screen. Validated by the service, with its messages.
 *
 * @param retiraA    "HH:mm", a 15-minute slot after now and up to the closing; null = Mostrador
 * @param nombre     optional (up to 60)
 * @param telefono   optional (up to 30)
 * @param usarCombos false = "Quitar combo" (everything by unit); null = true
 */
public record CrearPedidoRequest(@NotNull List<LineaPedidoRequest> lineas,
                                 @Schema(type = "string", example = "20:30") LocalTime retiraA,
                                 String nombre,
                                 String telefono,
                                 Boolean usarCombos) { }
