package com.sanmartin.empanadas_backend.catalogo.internal.application.command;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.util.List;

/**
 * @param comboId null = charged by unit (surtida)
 * @param dia     the weekday whose combos the automatic price may use; null = today's business day
 */
public record Cotizar(Long comboId, DayOfWeek dia,
                      @NotEmpty(message = "Elegí al menos una empanada") List<@Valid @NotNull LineaACotizar> lineas) {

    public record LineaACotizar(@NotNull(message = "Falta el producto") Long productoId,
                        @NotNull(message = "Falta la cantidad")
                        @Min(value = 1, message = "La cantidad tiene que ser mayor a 0") Integer cantidad) { }
}
