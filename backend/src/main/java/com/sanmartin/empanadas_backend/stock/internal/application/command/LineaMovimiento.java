package com.sanmartin.empanadas_backend.stock.internal.application.command;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One line of a manual stock change. A single command is a list of one line; the "Nuevo
 * movimiento" dialog sends several, applied in order in one transaction. The rules that depend on
 * the operation (positive quantity, {@code visto} required for AJUSTE...) live in the service.
 *
 * @param cantidad    INGRESO / EGRESO: how much, always positive; AJUSTE: the stock counted
 * @param visto       AJUSTE only (required there): the balance the user saw; a different current one is a 409
 * @param motivo      INGRESO / EGRESO only, optional free text
 * @param usarInsumos INGRESO of empanadas only: the "Usar insumos actuales" checkbox
 */
public record LineaMovimiento(
        @NotNull(message = "Falta el ítem") Long itemId,
        @NotNull(message = "Falta la operación") Operacion operacion,
        @NotNull(message = "Falta la cantidad") @Digits(integer = 14, fraction = 4, message = DIGITOS) BigDecimal cantidad,
        @PositiveOrZero(message = "El stock no puede ser negativo") @Digits(integer = 14, fraction = 4, message = DIGITOS)
        BigDecimal visto,
        @Size(max = 200, message = "El motivo admite hasta 200 caracteres") String motivo,
        boolean usarInsumos) {

    private static final String DIGITOS = "La cantidad admite hasta 14 enteros y 4 decimales";
}
