package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * The week's opening hours (S15).
 *
 * @param dias        the 7 days, Lunes to Domingo
 * @param diasQueAbre days with at least one interval ("Días que abre", used by Equilibrio)
 */
public record JornadaVista(@NotNull List<DiaJornadaVista> dias, @NotNull Integer diasQueAbre) { }
