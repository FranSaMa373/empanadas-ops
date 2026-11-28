package com.sanmartin.empanadas_backend.stock;

import java.util.List;

/**
 * What {@link StockDePedidos#descontarPedido} did.
 *
 * @param yaDescontado true when the order had already taken its stock: nothing was moved now,
 *                     {@code productos} are the quantities recorded then and carry no warnings
 * @param productos    one per product of the order, ascending product id
 * @param avisos       the warnings in Spanish, ready to show ("Carne: se produjeron 3 ..."); empty when none
 */
public record ResultadoPedidoStock(boolean yaDescontado, List<StockProductoPedido> productos, List<String> avisos) {

    public ResultadoPedidoStock {
        productos = List.copyOf(productos);
        avisos = List.copyOf(avisos);
    }

    public boolean conAvisos() {
        return !avisos.isEmpty();
    }
}
