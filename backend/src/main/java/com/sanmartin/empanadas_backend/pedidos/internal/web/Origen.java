package com.sanmartin.empanadas_backend.pedidos.internal.web;

import java.util.regex.Pattern;

/**
 * The {@code X-Origen} header: an id the client makes up per tab and sends on its changes, echoed in the
 * live events (see {@code PedidoCambiado}). It reaches other users' screens, so only a short simple id
 * passes; anything else is ignored (null), never an error.
 */
final class Origen {

    static final String HEADER = "X-Origen";
    private static final Pattern VALIDO = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private Origen() {
    }

    static String de(String header) {
        return header != null && VALIDO.matcher(header).matches() ? header : null;
    }
}
