package com.sanmartin.empanadas_backend.finanzas.internal.application.query;

import com.sanmartin.empanadas_backend.finanzas.internal.domain.CategoriaCosto;
import jakarta.validation.constraints.NotNull;

/** Active fixed costs of one category. Centavos, each total rounded once. */
public record TotalCategoria(@NotNull CategoriaCosto categoria, @NotNull Integer cantidad, @NotNull Long semanal,
                             @NotNull Long mensual) { }
