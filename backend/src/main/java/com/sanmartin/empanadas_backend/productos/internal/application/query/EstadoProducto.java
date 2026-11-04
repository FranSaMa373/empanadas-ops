package com.sanmartin.empanadas_backend.productos.internal.application.query;

/** Status filter of the products list. Inactive products are soft-deleted: hidden unless asked for. */
public enum EstadoProducto {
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
