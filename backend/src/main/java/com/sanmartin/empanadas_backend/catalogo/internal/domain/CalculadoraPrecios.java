package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Prices a set of empanadas outside combos. Pure function.
 * <p>
 * Everything is a "surtida": Σ cantidad × precio unidad of each product's tarifa ("internamente son
 * todas surtidas (las cuentas)"). Discounts only exist as combos, priced by the combo itself.
 */
public final class CalculadoraPrecios {

    private CalculadoraPrecios() {
    }

    public static PrecioPedido precioDe(List<LineaPrecio> lineas) {
        Map<Long, LineaPrecio> porProducto = new LinkedHashMap<>(); // keeps the order the client sent
        for (LineaPrecio linea : lineas) {
            porProducto.merge(linea.productoId(), linea,
                    (a, b) -> new LineaPrecio(a.productoId(), a.cantidad() + b.cantidad(), a.precioUnidad()));
        }
        List<Subtotal> subtotales = new ArrayList<>();
        long total = 0;
        for (LineaPrecio linea : porProducto.values()) {
            long subtotal = Math.multiplyExact(linea.cantidad(), linea.precioUnidad());
            subtotales.add(new Subtotal(linea.productoId(), linea.cantidad(), linea.precioUnidad(), subtotal));
            total = Math.addExact(total, subtotal);
        }
        return new PrecioPedido(total, List.copyOf(subtotales));
    }
}
