package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

/**
 * One row of the printed grid (S2, S10): every product of the comanda, ordered or not (0 = blank
 * cell), in the comanda's order; a product of the order that is no longer in the comanda goes last.
 *
 * @param horno to the oven (circled); 0 = blank
 * @param frita fried; 0 = blank
 */
public record FilaComanda(@NotNull Long productoId, @NotNull String nombreCorto, @NotNull Integer horno,
                          @NotNull Integer frita) { }
