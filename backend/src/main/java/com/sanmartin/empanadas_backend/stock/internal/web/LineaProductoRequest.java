package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.stock.internal.application.command.LineaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.command.Operacion;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One empanada of a "Nuevo movimiento". Shape checks only, like {@link LineaInsumoRequest}.
 *
 * @param cantidad    whole empanadas; for AJUSTE the stock counted
 * @param usarInsumos INGRESO only: the "Usar insumos actuales" checkbox; absent = unchecked
 */
public record LineaProductoRequest(
        @NotNull(message = "Falta el producto")
        Long productoId,

        @NotNull(message = "Falta la operación")
        Operacion operacion,

        @NotNull(message = "Falta la cantidad")
        @PositiveOrZero(message = "La cantidad no puede ser negativa")
        @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
        BigDecimal cantidad,

        @PositiveOrZero(message = "El stock no puede ser negativo")
        @Digits(integer = 14, fraction = 4, message = "La cantidad admite hasta 14 enteros y 4 decimales")
        BigDecimal visto,

        @Size(max = 200, message = "El motivo admite hasta 200 caracteres")
        String motivo,

        Boolean usarInsumos) {

    LineaMovimiento aLinea() {
        return new LineaMovimiento(productoId, operacion, cantidad, visto, motivo, Boolean.TRUE.equals(usarInsumos));
    }
}
