package com.sanmartin.empanadas_backend.stock.internal.application;

import lombok.Getter;

/**
 * A line of a stock command failed. Every command is a list of lines (a single command is a list
 * of one), so the use case always says which line failed and the web layer decides whether the
 * user sees it: the "Nuevo movimiento" endpoints print "Línea N:", the single-item ones show the
 * cause as it is (see {@link MensajesStock#enLinea}).
 */
@Getter
public class ErrorEnLinea extends RuntimeException {

    /** 0-based position of the line in the command. */
    private final int indice;
    /** A ConflictoException, DatoInvalidoException or NoEncontradoException with its own text. */
    private final RuntimeException causa;

    public ErrorEnLinea(int indice, RuntimeException causa) {
        super("Line %d: %s".formatted(indice + 1, causa.getMessage()), causa);
        this.indice = indice;
        this.causa = causa;
    }
}
