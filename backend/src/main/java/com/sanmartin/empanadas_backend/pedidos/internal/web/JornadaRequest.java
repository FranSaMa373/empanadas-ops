package com.sanmartin.empanadas_backend.pedidos.internal.web;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaSemana;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalTime;
import java.util.List;

/**
 * The whole week (S15): the 7 days once each; a day with no intervals is closed. Times "HH:mm" on
 * 15-minute marks, desde before hasta, not overlapping. Checked by the domain, so its Spanish
 * messages reach the screen.
 */
public record JornadaRequest(List<DiaJornadaRequest> dias) {

    public record DiaJornadaRequest(DiaSemana dia, List<IntervaloJornadaRequest> intervalos) { }

    public record IntervaloJornadaRequest(@Schema(type = "string", example = "12:00") LocalTime desde,
                                          @Schema(type = "string", example = "14:00") LocalTime hasta) { }
}
