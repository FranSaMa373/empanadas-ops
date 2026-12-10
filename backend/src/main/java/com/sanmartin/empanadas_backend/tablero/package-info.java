/**
 * The live board (S2): a Server-Sent Events stream, {@code GET /api/pedidos/eventos}, that tells every
 * logged-in screen (owner and staff) that an order changed, after its transaction committed. It is not the
 * source of truth: the screens read the orders again on each event and on reconnect. It listens to
 * {@code pedidos} (orders) and {@code usuarios} (a user's access revoked closes their streams); nothing
 * depends on it.
 */
@ApplicationModule(allowedDependencies = {"pedidos", "usuarios"})
package com.sanmartin.empanadas_backend.tablero;

import org.springframework.modulith.ApplicationModule;
