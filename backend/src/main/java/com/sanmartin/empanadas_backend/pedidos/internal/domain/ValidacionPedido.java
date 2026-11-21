package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The checks of a new {@link Pedido}: its lines and its optional texts (name, phone). */
final class ValidacionPedido {

    private ValidacionPedido() {
    }

    /** One line per product with at least one empanada; lines with 0 and 0 are dropped. */
    static List<PedidoLinea> lineas(List<LineaNueva> lineas) {
        Set<Long> productos = new HashSet<>();
        List<PedidoLinea> validas = new ArrayList<>();
        for (LineaNueva l : lineas) {
            if (l.horno() < 0 || l.frita() < 0) {
                throw new DatoInvalidoException("Las cantidades no pueden ser negativas");
            }
            if (l.horno() + l.frita() == 0) {
                continue;
            }
            if (!productos.add(l.productoId())) {
                throw new DatoInvalidoException("El producto %s está repetido en el pedido".formatted(l.nombre()));
            }
            validas.add(new PedidoLinea(l));
        }
        if (validas.isEmpty()) {
            throw new DatoInvalidoException("El pedido no tiene empanadas");
        }
        return validas;
    }

    /** Blank = none; otherwise stripped and at most {@code maximo} characters. */
    static String opcional(String texto, int maximo, String mensaje) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpio = texto.strip();
        if (limpio.length() > maximo) {
            throw new DatoInvalidoException(mensaje.formatted(maximo));
        }
        return limpio;
    }
}
