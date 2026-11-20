package com.sanmartin.empanadas_backend.finanzas.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Totals of the active fixed costs. Centavos; each total is rounded once from the exact sum,
 * so it may differ by a centavo from adding the rounded lines.
 *
 * @param porCategoria only categories with active costs, in the categories' order
 */
public record ResumenCostosFijos(@NotNull Integer cantidad, @NotNull Long semanal, @NotNull Long mensual,
                                 @NotNull List<TotalCategoria> porCategoria) { }
