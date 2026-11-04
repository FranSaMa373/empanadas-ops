package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

/** Status filter of the purchases list. Replaced versions of an edited purchase never appear. */
public enum EstadoCompra {
    /** Not voided. */
    VIGENTES,
    /** Voided on purpose (not the old versions an edit left behind). */
    ANULADAS,
    TODAS;

    /** The repository's view: false = valid only, true = voided only, null = both. */
    Boolean comoAnulada() {
        return switch (this) {
            case VIGENTES -> false;
            case ANULADAS -> true;
            case TODAS -> null;
        };
    }
}
