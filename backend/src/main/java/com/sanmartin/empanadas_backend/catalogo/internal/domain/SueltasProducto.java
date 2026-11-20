package com.sanmartin.empanadas_backend.catalogo.internal.domain;

/**
 * One product of the order after the combos took their empanadas.
 *
 * @param cantidad        all its empanadas in the order
 * @param sueltas         how many of them are charged by unit (the rest went into combos)
 * @param subtotalSueltas sueltas × precioUnidad
 */
public record SueltasProducto(Long productoId, int cantidad, int sueltas, long precioUnidad, long subtotalSueltas) { }
