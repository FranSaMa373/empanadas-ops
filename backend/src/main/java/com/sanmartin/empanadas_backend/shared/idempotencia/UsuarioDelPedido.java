package com.sanmartin.empanadas_backend.shared.idempotencia;

import java.util.Optional;

/**
 * Who sent the request, for {@link Idempotente}: a key identifies a submission of one person. A port
 * because {@code shared} cannot depend on {@code usuarios}; the application class wires it to
 * {@code UsuarioActualProvider}.
 */
@FunctionalInterface
public interface UsuarioDelPedido {

    /** The current user's id; empty without a session. */
    Optional<Long> id();
}
