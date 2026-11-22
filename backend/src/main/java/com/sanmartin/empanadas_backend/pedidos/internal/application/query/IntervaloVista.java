package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

/** One interval of a day's opening hours (S15), "HH:mm"; pickup is allowed at both ends. */
public record IntervaloVista(@NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "12:00")
                             LocalTime desde,
                             @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "14:00")
                             LocalTime hasta) { }
