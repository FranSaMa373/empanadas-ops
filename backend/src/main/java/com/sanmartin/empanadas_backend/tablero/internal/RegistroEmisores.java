package com.sanmartin.empanadas_backend.tablero.internal;

import com.sanmartin.empanadas_backend.usuarios.SesionesRevocadas;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.event.LogoutSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * The open streams of the live board (S2), per user, in memory (one JVM, like the login rate limit).
 *
 * <p>An open stream holds no request thread (Servlet async): only its socket, a small queue and a virtual
 * thread that writes that queue, in order, to that one client. Publishing an event or a heartbeat only puts
 * the frame in every queue (in one global order), so neither the request that made the change nor the other
 * screens wait for a slow client. A client that stops reading fills its queue; one more frame than
 * {@link #MAXIMO_EN_COLA} closes that stream alone (the browser reconnects and refetches).
 *
 * <p>A stream leaves the registry when it completes, times out ({@code app.tablero.duracion}), errors, a
 * write fails (a client that went away is noticed on the next heartbeat at the latest), its queue
 * overflows, or its user logs out or loses access ({@code SesionesRevocadas}). One more than
 * {@code app.tablero.maximo-por-usuario} closes that user's oldest; otherwise, past {@code app.tablero.maximo-total} a new one is refused with 503 and the screen
 * keeps polling. On shutdown every stream is closed before the server stops.
 */
@Slf4j
@Component
@EnableConfigurationProperties(TableroProperties.class)
public class RegistroEmisores {

    /** Frames waiting for one client; one more closes that stream (~50 events: it stopped reading). */
    static final int MAXIMO_EN_COLA = 50;

    private static final ThreadFactory ESCRITORES = Thread.ofVirtual().name("tablero-sse-", 0).factory();

    private final TableroProperties config;
    private final ScheduledExecutorService latidos;
    private final Object lock = new Object();
    /** Guarded by {@link #lock}. Oldest first. */
    private final Map<String, Deque<Canal>> porUsuario = new HashMap<>();
    /** Copy for the publishers; replaced under {@link #lock}. */
    private volatile List<Canal> todos = List.of();
    /** Guarded by {@link #lock}. */
    private boolean detenido;
    /** Frames enter the queues in one global order. */
    private final Object orden = new Object();

    RegistroEmisores(TableroProperties config) {
        this.config = config;
        this.latidos = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().name("tablero-latido").daemon().factory());
        long latido = config.latido().toMillis();
        latidos.scheduleWithFixedDelay(this::latir, latido, latido, TimeUnit.MILLISECONDS);
    }

    /** A new stream for {@code usuario}, starting with {@code :conectado} and the {@code retry:} hint. */
    SseEmitter abrir(String usuario) {
        SseEmitter emisor = new SseEmitter(config.duracion().toMillis());
        try {
            // Not written yet (the handler is not initialized): Spring sends it as soon as the stream opens.
            emisor.send(SseEmitter.event().comment("conectado").reconnectTime(config.reintento().toMillis()));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo abrir el stream", e);
        }
        Canal canal = new Canal(usuario, emisor);
        emisor.onCompletion(() -> quitar(canal));
        emisor.onTimeout(() -> {
            quitar(canal);
            completar(emisor);
        });
        emisor.onError(e -> quitar(canal));
        Canal desalojado = null;
        synchronized (lock) {
            Deque<Canal> suyos = porUsuario.get(usuario);
            // The user's own limit first: closing their oldest frees a place, so it is not a 503.
            boolean desaloja = suyos != null && suyos.size() >= config.maximoPorUsuario();
            if (detenido || (!desaloja && todos.size() >= config.maximoTotal())) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Demasiadas pantallas conectadas; se actualiza cada unos segundos");
            }
            if (suyos == null) {
                suyos = new ArrayDeque<>();
                porUsuario.put(usuario, suyos);
            }
            if (desaloja) {
                desalojado = suyos.pollFirst();
            }
            suyos.addLast(canal);
            copiar();
        }
        canal.iniciar();
        if (desalojado != null) {
            desalojado.cerrar();
        }
        return emisor;
    }

    /** Queues the event for every open stream; returns at once. */
    void difundir(EventoPedido evento) {
        publicar(SseEmitter.event().name(EventoPedido.NOMBRE).data(evento, MediaType.APPLICATION_JSON));
    }

    /** Logging out ends that user's streams at once (otherwise they would live up to {@code duracion}). */
    @EventListener
    void alCerrarSesion(LogoutSuccessEvent salida) {
        cerrarDe(salida.getAuthentication().getName());
    }

    /**
     * The user's access was revoked (deactivated, role changed, password changed or reset), after the commit:
     * their streams end like on logout, on every device (the caller's own screen reconnects with its session).
     * A failure is logged, never thrown: the change already committed and the other listeners must still run.
     */
    @TransactionalEventListener
    void alRevocarSesiones(SesionesRevocadas revocadas) {
        try {
            cerrarDe(revocadas.email());
        } catch (RuntimeException e) {
            log.error("Could not close the live board streams of a revoked user", e);
        }
    }

    private void cerrarDe(String usuario) {
        List<Canal> suyos;
        synchronized (lock) {
            Deque<Canal> quitados = porUsuario.remove(usuario);
            if (quitados == null) {
                return;
            }
            suyos = List.copyOf(quitados);
            copiar();
        }
        suyos.forEach(Canal::cerrar);
    }

    /** Open streams now (for tests and diagnostics). */
    public int conectados() {
        return todos.size();
    }

    /** Open streams of {@code usuario} now (for tests and diagnostics). */
    public int conectados(String usuario) {
        synchronized (lock) {
            Deque<Canal> suyos = porUsuario.get(usuario);
            return suyos == null ? 0 : suyos.size();
        }
    }

    /**
     * Closes every stream when the context starts closing, before the web server's graceful shutdown would
     * wait for them; the heartbeat stops last. Idempotent ({@code @PreDestroy} too).
     */
    @EventListener(ContextClosedEvent.class)
    @PreDestroy
    void detener() {
        List<Canal> abiertos;
        synchronized (lock) {
            detenido = true;
            abiertos = todos;
            porUsuario.clear();
            copiar();
        }
        abiertos.forEach(Canal::cerrar);
        latidos.shutdownNow();
    }

    private void latir() {
        // An exception here would cancel the schedule: no more heartbeats for anyone.
        try {
            publicar(SseEmitter.event().comment("latido"));
        } catch (RuntimeException e) {
            log.warn("Live board heartbeat failed", e);
        }
    }

    private void publicar(SseEmitter.SseEventBuilder evento) {
        // build() appends the frame's end each time it is called: once for all streams.
        Set<ResponseBodyEmitter.DataWithMediaType> frame = evento.build();
        synchronized (orden) {
            for (Canal canal : todos) {
                if (!canal.poner(frame)) {
                    log.debug("Live board client not reading: closing its stream");
                    quitar(canal);
                }
            }
        }
    }

    /** Leaves the registry and stops its writer (which completes the stream). Idempotent. */
    private void quitar(Canal canal) {
        synchronized (lock) {
            Deque<Canal> suyos = porUsuario.get(canal.usuario);
            if (suyos != null && suyos.remove(canal)) {
                if (suyos.isEmpty()) {
                    porUsuario.remove(canal.usuario);
                }
                copiar();
            }
        }
        canal.cerrar();
    }

    /** Under {@link #lock}. */
    private void copiar() {
        List<Canal> copia = new ArrayList<>();
        porUsuario.values().forEach(copia::addAll);
        todos = List.copyOf(copia);
    }

    private static void completar(SseEmitter emisor) {
        try {
            emisor.complete();
        } catch (Exception e) {
            log.debug("Stream already closed", e);
        }
    }

    /**
     * One client: its queue and the virtual thread that writes it. Only that thread writes to or completes
     * the stream after it opened (besides the container's timeout), so a write blocked on a client that
     * stopped reading blocks nobody else.
     */
    private final class Canal {

        final String usuario;
        final SseEmitter emisor;
        private final BlockingQueue<Set<ResponseBodyEmitter.DataWithMediaType>> cola =
                new ArrayBlockingQueue<>(MAXIMO_EN_COLA);
        private volatile boolean cerrado;
        private volatile Thread escritor;

        Canal(String usuario, SseEmitter emisor) {
            this.usuario = usuario;
            this.emisor = emisor;
        }

        void iniciar() {
            Thread hilo = ESCRITORES.newThread(this::escribir);
            escritor = hilo;
            hilo.start();
            if (cerrado) {
                hilo.interrupt();
            }
        }

        /** False when it is closed or its queue is full (it stopped reading). Never blocks. */
        boolean poner(Set<ResponseBodyEmitter.DataWithMediaType> frame) {
            return !cerrado && cola.offer(frame);
        }

        void cerrar() {
            if (cerrado) {
                return;
            }
            cerrado = true;
            cola.clear();
            Thread hilo = escritor;
            if (hilo != null && hilo != Thread.currentThread()) {
                hilo.interrupt();
            }
        }

        private void escribir() {
            try {
                while (!cerrado) {
                    emisor.send(cola.take());
                }
            } catch (InterruptedException e) {
                // Closed: complete below.
            } catch (Exception e) {
                // The client went away (IOException) or the stream already completed.
                log.debug("Live board write failed", e);
            } finally {
                quitar(this);
                completar(emisor);
            }
        }
    }
}
