package com.sanmartin.empanadas_backend.pedidos;

/**
 * An order changed and the change was saved (S2): {@code pedidos} publishes it inside the transaction and
 * listeners that need it only after commit (the live board, {@code tablero}) use a transactional listener,
 * so a rolled-back change (a 409) never goes out. It carries no order data: whoever shows orders reads
 * them again.
 *
 * @param numeroDelDia the number of the day ("N° 41")
 * @param estado       the order's state after the change ({@code TOMADO}, {@code EN_PREPARACION}, …)
 * @param origen       the {@code X-Origen} header of the request that made it (the client's tab), so that
 *                     tab can tell its own changes apart; null when absent or not a simple identifier
 */
public record PedidoCambiado(Tipo tipo, Long pedidoId, int numeroDelDia, String estado, String origen) {

    public enum Tipo {
        /** Taken: a new order in the print queue. */
        TOMADO,
        /** Moved on the board, forward or back (Para retirar, Retirado, Volver, Preparar). */
        ESTADO_CAMBIADO,
        /** The comanda came out the first time (TOMADO → EN_PREPARACION); a reprint changes nothing. */
        IMPRESO,
        COBRADO,
        COBRO_ANULADO,
        CANCELADO
    }
}
