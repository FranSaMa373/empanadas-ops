package com.sanmartin.empanadas_backend.productos.internal.application.query;

import java.math.BigDecimal;

/** Lightweight projection of one ingredient: just what the cost needs, no entities loaded. */
public record LineaCosto(Long productoId, int rinde, Long insumoId, BigDecimal cantidad) { }
