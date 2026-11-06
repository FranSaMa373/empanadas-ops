package com.sanmartin.empanadas_backend.stock.internal.web;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Supplies in by hand, without a purchase.
 *
 * @param cantidad in the supply's base unit
 * @param motivo   optional, free text ("me lo prestó el vecino")
 */
public record IngresoInsumoRequest(
        @NotNull(message = "Falta la cantidad")
        @Positive(message = "La cantidad debe ser mayor a cero")
        @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
        BigDecimal cantidad,

        @Size(max = 200, message = "El motivo admite hasta 200 caracteres")
        String motivo) { }
