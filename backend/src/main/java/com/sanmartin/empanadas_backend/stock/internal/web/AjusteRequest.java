package com.sanmartin.empanadas_backend.stock.internal.web;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Editing the stock number of a supply or product.
 *
 * @param contado what the user counted: the new balance
 * @param visto   the balance the user saw when they started editing; a different current one is a 409
 */
public record AjusteRequest(
        @NotNull(message = "Falta el stock contado")
        @PositiveOrZero(message = "El stock contado no puede ser negativo")
        @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
        BigDecimal contado,

        @NotNull(message = "Falta el stock que estabas viendo")
        @PositiveOrZero(message = "El stock no puede ser negativo")
        @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
        BigDecimal visto) { }
