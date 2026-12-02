package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Failed-login counter per client IP (IPv6 per /64, see {@link #clave}), kept in memory
 * (a single JVM serves the app). After {@link #MAX_FALLOS} failures inside a
 * {@link #VENTANA} window the IP is blocked until the window ends. A successful login
 * does not clear the counter: otherwise any valid account (an employee's) would buy
 * unlimited guesses against the others. Failures only expire with the window.
 * <p>
 * Memory is bounded: expired entries are swept when the map grows, and past
 * {@link #MAX_CLAVES} live entries new IPs are no longer tracked (they are simply
 * not limited, which beats running the JVM out of memory).
 * <p>
 * The same counter guards the current password of {@code PUT /api/me/password}, keyed per account
 * ({@code "u:" + id}, never an IP), so a stolen session cannot brute-force it: see {@link #bloqueoCuenta}.
 */
@Component
public class LimiteIntentosLogin {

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

    /** Time left until {@code ip} may try again, or empty if it is not blocked. */
    Optional<Duration> bloqueo(String ip) {
        return bloqueoDe(clave(ip));
    }

    void registrarFallo(String ip) {
        registrarFalloDe(clave(ip));
    }

    /** Time left until the account {@code usuarioId} may try its current password again, or empty. */
    public Optional<Duration> bloqueoCuenta(long usuarioId) {
        return bloqueoDe(claveCuenta(usuarioId));
    }

    /** A wrong current password for the account {@code usuarioId}. */
    public void registrarFalloCuenta(long usuarioId) {
        registrarFalloDe(claveCuenta(usuarioId));
    }

    /** Never an IP literal (those have no "u"), so accounts and addresses never share a counter. */
    static String claveCuenta(long usuarioId) {
        return "u:" + usuarioId;
    }

    private Optional<Duration> bloqueoDe(String clave) {
        Instant ahora = clock.instant();
        Intentos intentos = porClave.get(clave);
        if (intentos == null || intentos.vencido(ahora) || intentos.fallos() < MAX_FALLOS) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(ahora, intentos.inicio().plus(VENTANA)));
    }

    private void registrarFalloDe(String clave) {
        Instant ahora = clock.instant();
        limpiarSiHaceFalta(ahora);
        if (porClave.size() >= MAX_CLAVES && !porClave.containsKey(clave)) {
            return;
        }
        porClave.compute(clave, (k, actual) -> actual == null || actual.vencido(ahora)
                ? new Intentos(1, ahora)
                : new Intentos(actual.fallos() + 1, actual.inicio()));
    }

    /**
     * Counter key for a client address: IPv4 as is, IPv6 by its /64 prefix (a single
     * client usually gets a whole /64 and could rotate through it), IPv4-mapped IPv6 as
     * the IPv4. Anything that is not an IP literal is used verbatim (never resolved).
     */
    static String clave(String ip) {
        if (ip == null || ip.indexOf(':') < 0) {
            return ip;
        }
        int zona = ip.indexOf('%');
        String literal = zona >= 0 ? ip.substring(0, zona) : ip;
        InetAddress direccion;
        try {
            direccion = InetAddress.ofLiteral(literal);
        } catch (IllegalArgumentException e) {
            return ip;
        }
        if (direccion instanceof Inet4Address) {
            return direccion.getHostAddress();
        }
        byte[] bytes = direccion.getAddress();
        StringBuilder prefijo = new StringBuilder();
        for (int i = 0; i < 8; i += 2) {
            prefijo.append(Integer.toHexString(((bytes[i] & 0xff) << 8) | (bytes[i + 1] & 0xff))).append(':');
        }
        return prefijo.append(":/64").toString();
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
