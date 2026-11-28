package com.sanmartin.empanadas_backend.stock;

import java.math.BigDecimal;

/**
 * A supply that did not cover an order's automatic production: its stock went down only to 0.
 *
 * @param unidad      "g", "ml" or "u"
 * @param necesario   what the recipe needed
 * @param descontado  what was actually taken (the stock it had)
 */
public record InsumoFaltantePedido(Long insumoId, String insumo, String unidad, BigDecimal necesario,
                                   BigDecimal descontado) { }
