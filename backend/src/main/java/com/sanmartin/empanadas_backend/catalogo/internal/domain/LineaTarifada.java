package com.sanmartin.empanadas_backend.catalogo.internal.domain;

/** How many empanadas of one product, its tarifa and that tarifa's unit price (centavos). */
public record LineaTarifada(Long productoId, Long tarifaId, int cantidad, long precioUnidad) { }
