package com.sanmartin.empanadas_backend.pedidos.internal.application;

/**
 * One row of the order screen as it arrives: a product with its oven and fried counts. The same
 * product may come more than once (they add up); a row with 0 and 0 is ignored.
 */
public record LineaTomada(Long productoId, Integer horno, Integer frita) { }
