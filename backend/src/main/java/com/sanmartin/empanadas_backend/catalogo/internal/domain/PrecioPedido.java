package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import java.util.List;

/** Total in centavos and what each product adds. */
public record PrecioPedido(long total, List<Subtotal> subtotales) { }
