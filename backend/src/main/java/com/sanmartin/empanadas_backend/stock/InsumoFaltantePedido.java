package com.sanmartin.empanadas_backend.stock;

import java.math.BigDecimal;

/**
 * A supply whose stock did not cover an order's automatic production: the missing quantity was
 * added on the spot (origin AGREGADO_PEDIDO, valued at its last price) and then the full share
 * was spent, so it ends at 0. No purchase is recorded.
 *
 * @param unidad        "g", "ml" or "u"
 * @param necesario     what the recipe needed
 * @param agregado      what was added automatically (necesario minus the stock it had)
 * @param costoUnitario the supply's last price, centavos per base unit; null when it was never bought (warning)
 */
public record InsumoFaltantePedido(Long insumoId, String insumo, String unidad, BigDecimal necesario,
                                   BigDecimal agregado, BigDecimal costoUnitario) { }
