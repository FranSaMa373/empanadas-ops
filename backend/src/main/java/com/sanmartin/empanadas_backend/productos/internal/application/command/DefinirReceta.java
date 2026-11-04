package com.sanmartin.empanadas_backend.productos.internal.application.command;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.List;

/**
 * Creates or replaces a product's recipe. Field rules here (every channel gets them); rules that
 * need data (supply exists and is active, product active, no repeated supply) in the service and domain.
 * Same shape as the REST body, so the controller takes it as is.
 *
 * @param version the product version the client read; a stale one is a 409
 */
public record DefinirReceta(
        @NotNull(message = "Falta el rinde")
        @Min(value = 1, message = "El rinde debe ser al menos 1")
        Integer rinde,

        @NotEmpty(message = "La receta debe tener al menos un ingrediente")
        List<@Valid @NotNull Ingrediente> ingredientes,

        @NotNull(message = "Falta la versión")
        Long version) {

    public record Ingrediente(
            @NotNull(message = "Falta el insumo")
            Long insumoId,

            // Same shape as the column numeric(18,4).
            @NotNull(message = "Falta la cantidad")
            @Positive(message = "La cantidad debe ser mayor a cero")
            @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
            BigDecimal cantidad) { }
}
