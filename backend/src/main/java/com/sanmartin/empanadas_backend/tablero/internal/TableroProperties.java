package com.sanmartin.empanadas_backend.tablero.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Limits of the live stream ({@code app.tablero.*}).
 *
 * @param latido            a comment line this often, so proxies (Vercel, Render) do not cut an idle stream
 *                          and a client that went away is noticed on the next write
 * @param duracion          a stream ends after this long; the browser reconnects by itself (and refetches)
 * @param reintento         the {@code retry:} hint: how long EventSource waits before reconnecting
 * @param maximoPorUsuario  open streams per user; one more closes that user's oldest (most likely a dead tab)
 * @param maximoTotal       open streams in the whole application; one more is refused with 503
 */
@ConfigurationProperties("app.tablero")
public record TableroProperties(@DefaultValue("20s") Duration latido,
                                @DefaultValue("30m") Duration duracion,
                                @DefaultValue("3s") Duration reintento,
                                @DefaultValue("10") int maximoPorUsuario,
                                @DefaultValue("100") int maximoTotal) {
}
