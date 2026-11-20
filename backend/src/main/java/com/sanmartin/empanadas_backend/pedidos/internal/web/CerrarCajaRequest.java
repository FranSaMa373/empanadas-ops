package com.sanmartin.empanadas_backend.pedidos.internal.web;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * What the owner counted at the end of the night. Centavos, ≥ 0.
 *
 * @param fecha null = today; an earlier day can be closed when it was forgotten
 * @param nota  optional (up to 500)
 */
public record CerrarCajaRequest(LocalDate fecha, @NotNull Long contadoMp, @NotNull Long contadoEfectivo, String nota) { }
