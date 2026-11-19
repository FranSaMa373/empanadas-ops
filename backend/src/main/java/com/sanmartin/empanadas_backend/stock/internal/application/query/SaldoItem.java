package com.sanmartin.empanadas_backend.stock.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * The balance of one item.
 *
 * @param cantidad supplies in their base unit, empanadas in units
 */
public record SaldoItem(@NotNull Long itemId, @NotNull BigDecimal cantidad) { }
