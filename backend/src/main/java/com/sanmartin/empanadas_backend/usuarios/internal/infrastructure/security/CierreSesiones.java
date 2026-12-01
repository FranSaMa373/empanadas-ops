package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import com.sanmartin.empanadas_backend.usuarios.SesionesRevocadas;
import lombok.RequiredArgsConstructor;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Closes a user's Spring Session (JDBC) sessions, found by principal name (the email), after the change
 * that revoked them committed; a rolled back change closes nothing. The repository deletes in its own
 * transaction. The next request with a closed session's cookie is a 401.
 */
@Component
@RequiredArgsConstructor
class CierreSesiones {

    private final FindByIndexNameSessionRepository<? extends Session> sesiones;

    @TransactionalEventListener
    void alRevocar(SesionesRevocadas revocadas) {
        sesiones.findByPrincipalName(revocadas.email()).keySet().stream()
                .filter(id -> !id.equals(revocadas.salvoSesion()))
                .forEach(sesiones::deleteById);
    }
}
