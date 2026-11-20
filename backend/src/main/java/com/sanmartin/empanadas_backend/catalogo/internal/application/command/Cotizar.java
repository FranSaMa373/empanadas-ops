package com.sanmartin.empanadas_backend.catalogo.internal.application.command;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** @param comboId null = charged by unit (surtida) */
public record Cotizar(Long comboId,
                      @NotEmpty(message = "Elegí al menos una empanada") List<@Valid @NotNull LineaACotizar> lineas) {

    public record LineaACotizar(@NotNull(message = "Falta el producto") Long productoId,
                        @NotNull(message = "Falta la cantidad")
                        @Min(value = 1, message = "La cantidad tiene que ser mayor a 0") Integer cantidad) { }
}
