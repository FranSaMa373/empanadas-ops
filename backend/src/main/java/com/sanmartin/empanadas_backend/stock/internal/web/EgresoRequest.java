package com.sanmartin.empanadas_backend.stock.internal.web;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Shape checks only; whether the stock covers it lives in the service.
 *
 * @param cantidad supplies in their base unit, empanadas in whole units
 * @param motivo   optional, free text ("se echó a perder")
 */
public record EgresoRequest(
        @NotNull(message = "Falta la cantidad")
        @Positive(message = "La cantidad debe ser mayor a cero")
        @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
        BigDecimal cantidad,

        @Size(max = 200, message = "El motivo admite hasta 200 caracteres")
        String motivo) { }
