package com.sanmartin.empanadas_backend.stock;

/** One line of an order as the stock sees it: how many empanadas of a product. */
public record CantidadProductoPedido(Long productoId, int cantidad) { }
