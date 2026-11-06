package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.stock.internal.application.command.LineaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.command.Operacion;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One supply of a "Nuevo movimiento". Shape checks only; the rules that depend on the operation
 * (positive quantity for INGRESO/EGRESO, {@code visto} required for AJUSTE) live in the service.
 *
 * @param operacion what the user chose; an AJUSTE is stored as an INGRESO or an EGRESO
 * @param cantidad  INGRESO / EGRESO: how much; AJUSTE: the stock counted
 * @param visto     AJUSTE only: the stock the user saw
 * @param motivo    INGRESO / EGRESO only, optional
 */
public record LineaInsumoRequest(
        @NotNull(message = "Falta el insumo")
        Long insumoId,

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
        String motivo) {

    LineaMovimiento aLinea() {
        return new LineaMovimiento(insumoId, operacion, cantidad, visto, motivo, false);
    }
}
