package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.stock.internal.application.ErrorEnLinea;
import com.sanmartin.empanadas_backend.stock.internal.application.MensajesStock;

import java.util.function.Supplier;

/**
 * Where the web layer decides how a failed line reads. The use cases always say which line failed
 * ({@link ErrorEnLinea}); only the "Nuevo movimiento" endpoints, where the user sent a list, show
 * "Línea N:". Both rethrow the shared exception types, so {@code ApiExceptionHandler} keeps
 * mapping them to 400 / 404 / 409 with the same titles.
 */
final class LineasEnErrores {

    private LineasEnErrores() { }

    /** A single-item endpoint: the line is the request itself, its error reads as it always did. */
    static <T> T sinNumero(Supplier<T> comando) {
        try {
            return comando.get();
        } catch (ErrorEnLinea e) {
            throw e.getCausa();
        }
    }

    /** A list endpoint: "Línea N: " before the cause's text. */
    static <T> T numeradas(Supplier<T> comando) {
        try {
            return comando.get();
        } catch (ErrorEnLinea e) {
            String detalle = MensajesStock.enLinea(e);
            throw switch (e.getCausa()) {
                case ConflictoException c -> new ConflictoException(detalle, c);
                case DatoInvalidoException d -> new DatoInvalidoException(detalle, d);
                case NoEncontradoException n -> new NoEncontradoException(detalle, n);
                default -> e.getCausa();
            };
        }
    }
}
