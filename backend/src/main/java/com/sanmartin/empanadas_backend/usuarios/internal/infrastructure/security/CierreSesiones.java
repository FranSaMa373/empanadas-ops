package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import com.sanmartin.empanadas_backend.usuarios.SesionesRevocadas;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Closes a user's Spring Session (JDBC) sessions, found by principal name (the email), after the change
 * that revoked them committed; a rolled back change closes nothing. The repository deletes in its own
 * transaction. The next request with a closed session's cookie is a 401.
 * <p>
 * A failure here is logged, never thrown: the change already committed, its request must not turn into a 500
 * and the other listeners (the live board's) must still run. A session that could not be closed is still
 * refused on its next request ({@code FiltroSesionVigente}) when its user is inactive or has another role.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class CierreSesiones {

    private final FindByIndexNameSessionRepository<? extends Session> sesiones;

    @TransactionalEventListener
    void alRevocar(SesionesRevocadas revocadas) {
        try {
            sesiones.findByPrincipalName(revocadas.email()).keySet().stream()
                    .filter(id -> !id.equals(revocadas.salvoSesion()))
                    .forEach(this::borrar);
        } catch (RuntimeException e) {
            log.error("Could not close the revoked sessions of a user", e);
        }
    }

    private void borrar(String id) {
        try {
            sesiones.deleteById(id);
        } catch (RuntimeException e) {
            log.error("Could not close a revoked session", e);
        }
    }
}
