package com.sanmartin.empanadas_backend.productos.internal.domain;

import java.math.BigDecimal;

/** One ingredient as the caller states it: which supply and how much, raw, in its base unit. */
public record LineaReceta(Long insumoId, BigDecimal cantidad) { }
