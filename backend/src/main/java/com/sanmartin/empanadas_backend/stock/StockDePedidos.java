package com.sanmartin.empanadas_backend.stock;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Public port for the orders module (S3, D2): an order's empanadas leave stock when it is printed
 * and come back when it is cancelled. Only the manual order screen may go over the stock; a future
 * channel (the bot) must ask before calling {@link #descontarPedido}.
 *
 * <p>Both operations run in the caller's transaction (or their own), take the stock locks in the
 * global order (every product row, then every supply row, ids ascending) and are idempotent per
 * order: the order id is stored on its movements and a unique index (V17) guards each one.
 */
public interface StockDePedidos {

    /**
     * Takes the order's empanadas out of stock. For each product whose stock does not cover it, the
     * shortfall is first recorded as a production ingress (origin PRODUCCION_PEDIDO) that spends
     * the recipe's supplies like "Usar insumos actuales", but never blocks: a short supply goes
     * down only to 0 (the movement keeps what was needed) and is reported in the result; a product
     * without recipe gets the shortfall as an ingress without supplies, also reported. Then the
     * EGRESO of the ordered quantity (origin PEDIDO, motivo "Pedido N° 37").
     *
     * <p>Calling it again for the same order changes nothing and answers
     * {@link ResultadoPedidoStock#yaDescontado()} true with the quantities already recorded.
     *
     * @param numeroDelDia the number the order has on the comanda, for the movements' motivo
     * @param productos    at least one line; a product repeated is summed
     * @throws com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException  empty list or quantity not positive
     * @throws com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException  unknown product
     */
    ResultadoPedidoStock descontarPedido(Long pedidoId, int numeroDelDia, List<CantidadProductoPedido> productos,
                                         Long usuarioId);

    /**
     * Cancellation of a taken order: what {@link #descontarPedido} took leaves an INGRESO back
     * (origin CANCELACION_PEDIDO). The automatic production is NOT undone (D2): those empanadas
     * were made and the supplies spent. An order that never took stock returns nothing; calling it
     * twice returns once.
     */
    void devolverPedido(Long pedidoId, int numeroDelDia, Long usuarioId);

    /**
     * Today's stock of each product, for the order screen (S1): staff see it there while
     * {@code /api/stock} stays owner only. Read-only, no lock: it is information, not a reservation.
     *
     * @return one entry per requested id, 0 for a product that never moved; empty for an empty set
     */
    Map<Long, BigDecimal> saldosDeProductos(Set<Long> productoIds);
}
