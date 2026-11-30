package com.sanmartin.empanadas_backend.tablero.internal;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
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
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The open streams of the live board (S2), per user, in memory (one JVM, like the login rate limit).
 *
 * <p>An open stream holds no request thread (Servlet async): only its socket and a small buffer. All writes
 * after the first frame (events and heartbeats) run on one daemon thread, in order, so a change is never
 * delivered out of order and the request that made it never waits for a slow client. A stream leaves the
 * registry when it completes, times out ({@code app.tablero.duracion}), errors, or a write fails (a client
 * that went away is noticed on the next heartbeat at the latest). One more than
 * {@code app.tablero.maximo-por-usuario} closes that user's oldest; past {@code app.tablero.maximo-total}
 * a new one is refused with 503 and the screen keeps polling.
 */
@Slf4j
@Component
@EnableConfigurationProperties(TableroProperties.class)
public class RegistroEmisores {

    private final TableroProperties config;
    private final ScheduledExecutorService envios;
    private final Object lock = new Object();
    /** Guarded by {@link #lock}. Oldest first. */
    private final Map<String, Deque<SseEmitter>> porUsuario = new HashMap<>();
    /** Copy for the sending thread; replaced under {@link #lock}. */
    private volatile List<SseEmitter> todos = List.of();

    RegistroEmisores(TableroProperties config) {
        this.config = config;
        this.envios = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().name("tablero-sse").daemon().factory());
        long latido = config.latido().toMillis();
        envios.scheduleWithFixedDelay(this::latir, latido, latido, TimeUnit.MILLISECONDS);
    }

    /** A new stream for {@code usuario}, starting with {@code :conectado} and the {@code retry:} hint. */
    SseEmitter abrir(String usuario) {
        SseEmitter emisor = new SseEmitter(config.duracion().toMillis());
        emisor.onCompletion(() -> quitar(emisor));
        emisor.onTimeout(() -> {
            quitar(emisor);
            emisor.complete();
        });
        emisor.onError(e -> quitar(emisor));
        try {
            // Not written yet (the handler is not initialized): Spring sends it as soon as the stream opens.
            emisor.send(SseEmitter.event().comment("conectado").reconnectTime(config.reintento().toMillis()));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo abrir el stream", e);
        }
        SseEmitter desalojado = null;
        synchronized (lock) {
            if (todos.size() >= config.maximoTotal()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Demasiadas pantallas conectadas; se actualiza cada unos segundos");
            }
            Deque<SseEmitter> suyos = porUsuario.computeIfAbsent(usuario, u -> new ArrayDeque<>());
            if (suyos.size() >= config.maximoPorUsuario()) {
                desalojado = suyos.pollFirst();
            }
            suyos.addLast(emisor);
            copiar();
        }
        if (desalojado != null) {
            cerrar(desalojado);
        }
        return emisor;
    }

    /** Queues the event for every open stream; returns at once. */
    void difundir(EventoPedido evento) {
        try {
            envios.execute(() -> enviarATodos(SseEmitter.event().name(EventoPedido.NOMBRE)
                    .data(evento, MediaType.APPLICATION_JSON)));
        } catch (RuntimeException e) {
            log.debug("Live event dropped (shutting down): {}", evento, e);
        }
    }

    /** Open streams now (for tests and diagnostics). */
    public int conectados() {
        return todos.size();
    }

    @PreDestroy
    void detener() {
        envios.shutdownNow();
        List<SseEmitter> abiertos;
        synchronized (lock) {
            abiertos = todos;
            porUsuario.clear();
            copiar();
        }
        abiertos.forEach(this::cerrar);
    }

    private void latir() {
        enviarATodos(SseEmitter.event().comment("latido"));
    }

    private void enviarATodos(SseEmitter.SseEventBuilder evento) {
        // build() appends the frame's end each time it is called: once for all streams.
        Set<ResponseBodyEmitter.DataWithMediaType> frame = evento.build();
        for (SseEmitter emisor : todos) {
            try {
                emisor.send(frame);
            } catch (Exception e) {
                // The client went away (IOException) or the stream already completed: the container
                // finishes it; it only has to leave the registry.
                quitar(emisor);
            }
        }
    }

    private void quitar(SseEmitter emisor) {
        synchronized (lock) {
            porUsuario.values().removeIf(suyos -> suyos.remove(emisor) && suyos.isEmpty());
            copiar();
        }
    }

    /** Under {@link #lock}. */
    private void copiar() {
        List<SseEmitter> copia = new ArrayList<>();
        porUsuario.values().forEach(copia::addAll);
        todos = List.copyOf(copia);
    }

    private void cerrar(SseEmitter emisor) {
        try {
            emisor.complete();
        } catch (Exception e) {
            log.debug("Stream already closed", e);
        }
    }
}
