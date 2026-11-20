package com.sanmartin.empanadas_backend.catalogo.internal.domain;

/** What one product adds to the total: cantidad × precio unidad, in centavos. */
public record Subtotal(Long productoId, int cantidad, long precioUnidad, long subtotal) { }
