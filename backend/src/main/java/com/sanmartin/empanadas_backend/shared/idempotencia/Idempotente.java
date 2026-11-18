package com.sanmartin.empanadas_backend.shared.idempotencia;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.Duration;

/**
 * A controller method that creates or moves something: it requires an {@value #ENCABEZADO} header (a
 * UUID the client picks per submission) and runs at most once per key and user. "si una persona
 * apreta 15 veces el boton de guardar compra igualmente se deberia mandar una unica compra" (S18).
 * <p>
 * The first request with a key runs the method and stores its answer in the same transaction; a
 * repeated key answers the stored status and body without running it again, also while the first
 * one is still running (it waits for it). Errors are not stored: the transaction rolls back, the key
 * with it, and a retry runs normally. The same key on another endpoint or with another body is a 422.
 * Keys last {@link #VIGENCIA}. See {@link IdempotenciaInterceptor}.
 * <p>
 * Put it on the web layer only: the method's {@code @ResponseStatus} is the status stored, and its
 * {@code @RequestBody} (with the concrete path) is what "the same request" means.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotente {

    String ENCABEZADO = "Idempotency-Key";

    /** How long a key protects a submission; after that the same key is a new request. */
    Duration VIGENCIA = Duration.ofHours(24);
}
