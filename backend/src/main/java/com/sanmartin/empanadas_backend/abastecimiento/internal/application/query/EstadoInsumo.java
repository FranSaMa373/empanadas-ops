package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

/** Status filter of the supplies list. Inactive supplies are soft-deleted: hidden unless asked for. */
public enum EstadoInsumo {
    ACTIVOS,
    INACTIVOS,
    TODOS;

    /** The repository's view: true = active only, false = inactive only, null = both. */
    public Boolean comoActivo() {
        return switch (this) {
            case ACTIVOS -> true;
            case INACTIVOS -> false;
            case TODOS -> null;
        };
    }
}
