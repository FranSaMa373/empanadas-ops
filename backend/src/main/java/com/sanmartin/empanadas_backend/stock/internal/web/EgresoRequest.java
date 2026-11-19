package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.shared.validation.CantidadStock;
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
        // Negative or zero both read "mayor a cero", as before the composed constraint.
        @CantidadStock(negativa = "La cantidad debe ser mayor a cero")
        @Positive(message = "La cantidad debe ser mayor a cero")
        BigDecimal cantidad,

        @Size(max = 200, message = "El motivo admite hasta 200 caracteres")
        String motivo) { }
