package com.sanmartin.empanadas_backend.finanzas.internal.application.query;

import com.sanmartin.empanadas_backend.finanzas.internal.domain.EscenarioEquilibrio;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Break-even as a range (see {@link com.sanmartin.empanadas_backend.finanzas.internal.domain.PuntoEquilibrio}).
 *
 * @param semanalFijos active fixed costs per week, centavos
 * @param diasAbiertos days with opening hours in pedidos' week (0–7, S15)
 * @param minimo       null when no product has a positive margin
 * @param maximo       null when no product has a positive margin or one of them does not cover (see noCubren)
 * @param sinMargen    active products left out: no price or no complete cost
 * @param noCubren     active products with margin ≤ 0
 */
public record EquilibrioVista(@NotNull Long semanalFijos, @NotNull Integer diasAbiertos, EscenarioEquilibrio minimo,
                              EscenarioEquilibrio maximo, @NotNull List<String> sinMargen,
                              @NotNull List<String> noCubren) { }
