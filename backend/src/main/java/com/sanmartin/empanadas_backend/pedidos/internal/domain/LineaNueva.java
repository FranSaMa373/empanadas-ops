package com.sanmartin.empanadas_backend.pedidos.internal.domain;

/**
 * One product of an order being taken, with the name and price it has now (they are frozen).
 *
 * @param horno        empanadas to the oven (circled on the comanda)
 * @param frita        fried empanadas
 * @param precioUnidad centavos, the unit price of the product's tarifa
 */
public record LineaNueva(Long productoId, String nombre, String nombreCorto, int horno, int frita, long precioUnidad) { }
