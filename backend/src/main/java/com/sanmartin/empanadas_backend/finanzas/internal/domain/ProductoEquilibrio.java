package com.sanmartin.empanadas_backend.finanzas.internal.domain;

/** @param margenUnidad contribution margin of one empanada in centavos; null without price or complete cost */
public record ProductoEquilibrio(Long id, String nombre, Long margenUnidad) { }
