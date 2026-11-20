package com.sanmartin.empanadas_backend.pedidos.internal.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

/** "HH:mm", on 15-minute marks, opening before closing. */
public record HorarioPedidosRequest(@NotNull @Schema(type = "string", example = "19:00") LocalTime apertura,
                                    @NotNull @Schema(type = "string", example = "23:00") LocalTime cierre) { }
