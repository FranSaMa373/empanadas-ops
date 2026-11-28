package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaSemana;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** A weekday with its intervals, sorted; empty = closed (only Mostrador). */
public record DiaJornadaVista(@NotNull DiaSemana dia, @NotNull List<IntervaloVista> intervalos) { }
