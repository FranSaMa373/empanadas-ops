package com.sanmartin.empanadas_backend.stock;

import java.math.BigDecimal;
import java.util.List;

/**
 * The movements an order made on one product.
 *
 * @param producto          its name
 * @param egresadas         the EGRESO of the order (origin PEDIDO)
 * @param producidas        the shortfall produced first (origin PRODUCCION_PEDIDO); 0 when the stock covered it
 * @param sinReceta         the product has no recipe: the shortfall entered without spending supplies (warning)
 * @param insumosFaltantes  supplies of the recipe that did not cover the production: the missing quantity was
 *                          added at their last price (a warning only when they have none)
 */
public record StockProductoPedido(Long productoId, String producto, BigDecimal egresadas, BigDecimal producidas,
                                  boolean sinReceta, List<InsumoFaltantePedido> insumosFaltantes) {

    public StockProductoPedido {
        insumosFaltantes = List.copyOf(insumosFaltantes);
    }
}
