package com.sanmartin.empanadas_backend.tablero.internal;

import com.sanmartin.empanadas_backend.pedidos.PedidoCambiado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Order changes go to the open streams only after their transaction committed (a 409 rolls back and sends
 * nothing). A plain transactional listener on purpose, not {@code @ApplicationModuleListener}: a lost live
 * notification is harmless (screens refetch on reconnect and poll slowly), so it is not stored in the
 * event publication registry ({@code spring.modulith.events.registry-trigger-annotation}). It only hands
 * the event to each stream's queue (never blocks), so a slow client never delays the request that made the
 * change.
 */
@Component
@RequiredArgsConstructor
class OyentePedidos {

    private final RegistroEmisores registro;

    @TransactionalEventListener
    void alCambiar(PedidoCambiado cambio) {
        registro.difundir(EventoPedido.de(cambio));
    }
}
