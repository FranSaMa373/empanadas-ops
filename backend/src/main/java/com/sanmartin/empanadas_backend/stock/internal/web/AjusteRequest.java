package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.shared.validation.CantidadStock;

import java.math.BigDecimal;

/**
 * Editing the stock number of a supply or product.
 *
 * @param contado what the user counted: the new balance
 * @param visto   the balance the user saw when they started editing; a different current one is a 409
 */
public record AjusteRequest(
        @CantidadStock(falta = "Falta el stock contado", negativa = "El stock contado no puede ser negativo")
        BigDecimal contado,

        @CantidadStock(falta = "Falta el stock que estabas viendo", negativa = "El stock no puede ser negativo")
        BigDecimal visto) { }
