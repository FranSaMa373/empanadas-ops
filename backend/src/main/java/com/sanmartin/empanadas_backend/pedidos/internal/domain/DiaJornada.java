package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import java.util.List;

/** A weekday with its intervals; none = closed that day (only Mostrador). */
public record DiaJornada(DiaSemana dia, List<IntervaloJornada> intervalos) { }
