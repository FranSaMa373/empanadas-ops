package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Break-even as a range while there are no sales to give the real mix.
 *
 * @param minimo    with the product that leaves the most; null when no product has a positive margin
 * @param maximo    with the product that leaves the least; null when no product has a positive margin
 *                  or some product has a margin ≤ 0 ("no se cubre": selling only that never covers)
 * @param sinMargen products left out because they have no price or no complete cost
 * @param noCubren  products whose margin is zero or negative
 */
public record PuntoEquilibrio(EscenarioEquilibrio minimo, EscenarioEquilibrio maximo,
                              @NotNull List<String> sinMargen, @NotNull List<String> noCubren) { }
