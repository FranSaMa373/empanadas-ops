package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

/** Opening hours (P1); 19:00–23:00 until the owner sets them. "HH:mm". */
public record HorarioPedidos(@NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "19:00")
                             LocalTime apertura,
                             @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "23:00")
                             LocalTime cierre) { }
