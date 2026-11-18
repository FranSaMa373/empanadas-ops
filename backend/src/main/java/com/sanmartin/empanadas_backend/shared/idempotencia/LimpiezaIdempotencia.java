package com.sanmartin.empanadas_backend.shared.idempotencia;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Deletes keys older than {@link Idempotente#VIGENCIA} once a day. Only housekeeping: an expired key
 * that is still in the table already behaves as new (see {@link RegistroIdempotencia#reservar}).
 */
@Component
@RequiredArgsConstructor
class LimpiezaIdempotencia {

    private static final Logger log = LoggerFactory.getLogger(LimpiezaIdempotencia.class);

    private final RegistroIdempotencia registro;
    private final Clock clock;

    /** 04:00 in the shop's zone: nobody is loading purchases or stock at that hour. */
    @Scheduled(cron = "0 0 4 * * *", zone = "America/Argentina/Buenos_Aires")
    void limpiar() {
        int borradas = registro.borrarVencidas(Instant.now(clock).minus(Idempotente.VIGENCIA));
        if (borradas > 0) {
            log.info("Claves de idempotencia vencidas borradas: {}", borradas);
        }
    }
}
