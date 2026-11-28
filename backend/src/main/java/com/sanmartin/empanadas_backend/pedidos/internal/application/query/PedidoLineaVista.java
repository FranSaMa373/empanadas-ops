package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

/**
 * One product of an order, frozen when it was taken.
 *
 * @param nombreCorto  what the comanda prints
 * @param horno        to the oven (circled)
 * @param frita        fried
 * @param precioUnidad centavos
 */
public record PedidoLineaVista(@NotNull Long productoId, @NotNull String nombre, @NotNull String nombreCorto,
                               @NotNull Integer horno, @NotNull Integer frita, @NotNull Long precioUnidad) { }
