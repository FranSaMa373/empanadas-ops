package com.sanmartin.empanadas_backend.finanzas.internal.application.query;

import com.sanmartin.empanadas_backend.finanzas.internal.domain.CategoriaCosto;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.Frecuencia;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * A fixed cost in the list. Centavos.
 *
 * @param montoActual  the latest amount dated up to today, in the cost's own frequency
 * @param vigenteDesde the date that amount applies from
 * @param semanal      the current amount per week (rounded once)
 * @param mensual      the current amount per month (rounded once)
 */
public record CostoFijoFila(@NotNull Long id, @NotNull String concepto, @NotNull CategoriaCosto categoria,
                            @NotNull Frecuencia frecuencia, @NotNull Long montoActual, @NotNull LocalDate vigenteDesde,
                            @NotNull Long semanal, @NotNull Long mensual, @NotNull Boolean activo,
                            @NotNull Long version) { }
