package com.sanmartin.empanadas_backend.stock.internal.domain;

import lombok.Getter;

import java.math.BigDecimal;

/**
 * The stock does not cover an egress. Carries the data, not the user's text: the item's name and
 * unit live in other modules, so the application builds the message (see {@code MensajesStock}).
 */
@Getter
public class StockInsuficiente extends RuntimeException {

    private final ItemStock item;
    private final BigDecimal disponible;
    private final BigDecimal pedido;

    public StockInsuficiente(ItemStock item, BigDecimal disponible, BigDecimal pedido) {
        super("Not enough stock of %s: %s, asked %s".formatted(item, disponible, pedido));
        this.item = item;
        this.disponible = disponible;
        this.pedido = pedido;
    }
}
