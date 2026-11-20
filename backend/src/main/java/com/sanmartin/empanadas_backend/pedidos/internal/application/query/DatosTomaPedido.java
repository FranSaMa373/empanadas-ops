package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * What the order screen needs to start (S1, P1, S9), from the server's clock.
 *
 * @param ahora          "HH:mm" in Argentina ("Hora: 20:02")
 * @param horarios       the pickup times offered: every 15 minutes after now up to the closing ("HH:mm")
 * @param proximoNumero  the number the next order would get; a hint, not reserved (two counters at
 *                       once may see the same one; the order gets its real number when taken)
 */
public record DatosTomaPedido(@NotNull LocalDate fecha,
                              @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "20:02")
                              LocalTime ahora,
                              @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "19:00")
                              LocalTime apertura,
                              @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "23:00")
                              LocalTime cierre,
                              @NotNull @ArraySchema(schema = @Schema(example = "20:15")) List<String> horarios,
                              @NotNull Integer proximoNumero,
                              @NotNull List<ProductoTomaPedido> productos) { }
