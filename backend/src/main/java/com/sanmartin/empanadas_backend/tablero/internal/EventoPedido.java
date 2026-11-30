package com.sanmartin.empanadas_backend.tablero.internal;

import com.sanmartin.empanadas_backend.pedidos.PedidoCambiado;

/**
 * The {@code data:} of an {@code event:pedido} frame. Only enough to react (refetch, sound, skip the tab's
 * own changes); the screens read the order itself from the API.
 *
 * @param tipo   {@code TOMADO}, {@code ESTADO_CAMBIADO}, {@code IMPRESO}, {@code COBRADO}, {@code COBRO_ANULADO}
 *               or {@code CANCELADO}
 * @param estado the order's state after the change
 * @param origen the {@code X-Origen} of the request that made the change; null when none
 */
record EventoPedido(String tipo, Long pedidoId, int numeroDelDia, String estado, String origen) {

    static final String NOMBRE = "pedido";

    static EventoPedido de(PedidoCambiado e) {
        return new EventoPedido(e.tipo().name(), e.pedidoId(), e.numeroDelDia(), e.estado(), e.origen());
    }
}
