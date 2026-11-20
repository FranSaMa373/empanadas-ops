package com.sanmartin.empanadas_backend.catalogo;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * The price of an order in centavos: combos applied plus the rest by unit.
 *
 * @param total          what to charge
 * @param totalPorUnidad what it would cost with no combo ("Por unidad saldría $ Y"); total ≤ this
 * @param combos         applied combos, by id; empty when none helps or with usarCombos = false
 * @param lineas         every product of the order, in the order it first appeared
 * @param limiteSuperado the order was too big to search combos: priced by unit
 */
public record PrecioOptimo(@NotNull Long total, @NotNull Long totalPorUnidad, @NotNull List<ComboAplicado> combos,
                           @NotNull List<LineaPrecioOptimo> lineas, @NotNull Boolean limiteSuperado) { }
