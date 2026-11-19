package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.shared.validation.CantidadStock;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Empanadas in.
 *
 * @param cantidad    whole empanadas (a decimal is a 400 from the service)
 * @param usarInsumos the "Usar insumos actuales" checkbox: spend the recipe's supplies
 * @param motivo      optional, stored on the empanadas' movement (with or without the checkbox)
 */
// @NotNull on the primitive too: springdoc reads it to mark the field required in the OpenAPI contract.
public record IngresoProductoRequest(
        // Negative or zero both read "mayor a cero", as before the composed constraint.
        @CantidadStock(negativa = "La cantidad debe ser mayor a cero")
        @Positive(message = "La cantidad debe ser mayor a cero")
        BigDecimal cantidad,

        @NotNull boolean usarInsumos,

        @Size(max = 200, message = "El motivo admite hasta 200 caracteres")
        String motivo) { }
