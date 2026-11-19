package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.shared.validation.CantidadStock;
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
        // Negative or zero both read "mayor a cero", as before the composed constraint.
        @CantidadStock(negativa = "La cantidad debe ser mayor a cero")
        @Positive(message = "La cantidad debe ser mayor a cero")
        BigDecimal cantidad,

        @Size(max = 200, message = "El motivo admite hasta 200 caracteres")
        String motivo) { }
