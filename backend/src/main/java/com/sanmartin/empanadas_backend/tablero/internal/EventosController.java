package com.sanmartin.empanadas_backend.tablero.internal;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.security.Principal;

/**
 * {@code GET /api/pedidos/eventos}: the live stream of order changes for owner and staff (under
 * {@code /api/pedidos/**} in SecurityConfig; 401 without a session). It starts with {@code :conectado} and the
 * {@code retry:} hint, sends {@code :latido} every {@code app.tablero.latido} and an {@code event:pedido}
 * frame per committed change ({@link EventoPedido} as JSON). {@code X-Accel-Buffering: no} asks reverse
 * proxies not to buffer it; {@code Cache-Control: no-store} comes from SecurityConfig.
 */
@RestController
@RequiredArgsConstructor
class EventosController {

    private final RegistroEmisores registro;

    @GetMapping(path = "/api/pedidos/eventos", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter eventos(Principal usuario, HttpServletResponse response) {
        response.setHeader("X-Accel-Buffering", "no");
        return registro.abrir(usuario.getName());
    }
}
