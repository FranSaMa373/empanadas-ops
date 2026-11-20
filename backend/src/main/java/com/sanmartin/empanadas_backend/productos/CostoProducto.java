package com.sanmartin.empanadas_backend.productos;

import java.util.Objects;

/**
 * The direct cost of one empanada, as other modules see it.
 *
 * @param centavosPorUnidad null unless {@link EstadoCosto#COMPLETO}: a partial sum would lie
 */
public record CostoProducto(Long id, String nombre, boolean activo, EstadoCosto estado, Long centavosPorUnidad) {

    public CostoProducto {
        Objects.requireNonNull(estado);
    }

    public boolean tieneCosto() {
        return estado == EstadoCosto.COMPLETO;
    }
}
