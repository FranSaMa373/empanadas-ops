package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/**
 * A stored cash close (S7). Centavos; the expected amounts are the ones when it was closed;
 * differences = counted − expected (negative = missing).
 *
 * @param cerradoPor the name of who closed it
 */
public record CierreRegistrado(@NotNull Long esperadoMp, @NotNull Long esperadoEfectivo, @NotNull Long contadoMp,
                               @NotNull Long contadoEfectivo, @NotNull Long diferenciaMp,
                               @NotNull Long diferenciaEfectivo, @NotNull Long diferenciaTotal, String nota,
                               @NotNull String cerradoPor, @NotNull Instant creadoEn) { }
