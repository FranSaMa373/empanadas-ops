package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import java.util.List;

/**
 * The cheapest price of an order, in centavos.
 *
 * @param totalPorUnidad what the same empanadas cost with no combo
 * @param combos         applied combos, by combo id
 * @param productos      every product of the order, in the order it first appeared
 * @param limiteSuperado the order was too big to search: priced by unit, no combo applied
 */
public record PrecioConCombos(long total, long totalPorUnidad, List<UsoCombo> combos, List<SueltasProducto> productos,
                              boolean limiteSuperado) { }
