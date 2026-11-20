package com.sanmartin.empanadas_backend.catalogo.internal.domain;

/** How many empanadas of one product, and the unit price of its tarifa (centavos). */
public record LineaPrecio(Long productoId, int cantidad, long precioUnidad) { }
