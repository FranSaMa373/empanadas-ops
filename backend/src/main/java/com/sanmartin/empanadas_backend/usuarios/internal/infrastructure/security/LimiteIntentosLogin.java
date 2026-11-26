package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Failed-login counter per client IP, kept in memory (a single JVM serves the app).
 * After {@link #MAX_FALLOS} failures inside a {@link #VENTANA} window the IP is blocked
 * until the window ends; a successful login clears its counter.
 * <p>
 * Memory is bounded: expired entries are swept when the map grows, and past
 * {@link #MAX_CLAVES} live entries new IPs are no longer tracked (they are simply
 * not limited, which beats running the JVM out of memory).
 */
@Component
class LimiteIntentosLogin {

    static final int MAX_FALLOS = 5;
    static final Duration VENTANA = Duration.ofMinutes(15);
    static final int LIMPIAR_DESDE = 1_000;
    static final int MAX_CLAVES = 50_000;
    private static final Duration ENTRE_LIMPIEZAS = Duration.ofSeconds(30);

    private record Intentos(int fallos, Instant inicio) {
        boolean vencido(Instant ahora) {
            return !ahora.isBefore(inicio.plus(VENTANA));
        }
    }

    private final ConcurrentMap<String, Intentos> porClave = new ConcurrentHashMap<>();
    private final AtomicReference<Instant> ultimaLimpieza = new AtomicReference<>(Instant.EPOCH);
    private final Clock clock;

    LimiteIntentosLogin(Clock clock) {
        this.clock = clock;
    }

    /** Time left until {@code clave} may try again, or empty if it is not blocked. */
    Optional<Duration> bloqueo(String clave) {
        Instant ahora = clock.instant();
        Intentos intentos = porClave.get(clave);
        if (intentos == null || intentos.vencido(ahora) || intentos.fallos() < MAX_FALLOS) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(ahora, intentos.inicio().plus(VENTANA)));
    }

    void registrarFallo(String clave) {
        Instant ahora = clock.instant();
        limpiarSiHaceFalta(ahora);
        if (porClave.size() >= MAX_CLAVES && !porClave.containsKey(clave)) {
            return;
        }
        porClave.compute(clave, (k, actual) -> actual == null || actual.vencido(ahora)
                ? new Intentos(1, ahora)
                : new Intentos(actual.fallos() + 1, actual.inicio()));
    }

    void reiniciar(String clave) {
        porClave.remove(clave);
    }

    private void limpiarSiHaceFalta(Instant ahora) {
        if (porClave.size() < LIMPIAR_DESDE) {
            return;
        }
        Instant anterior = ultimaLimpieza.get();
        if (ahora.isBefore(anterior.plus(ENTRE_LIMPIEZAS)) || !ultimaLimpieza.compareAndSet(anterior, ahora)) {
            return;
        }
        porClave.values().removeIf(intentos -> intentos.vencido(ahora));
    }
}
