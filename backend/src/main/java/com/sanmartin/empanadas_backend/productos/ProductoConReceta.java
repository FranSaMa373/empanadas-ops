package com.sanmartin.empanadas_backend.productos;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;

import java.util.List;

/**
 * A product and its recipe, as other modules see it.
 *
 * @param rinde        empanadas one batch yields; null = the product has no recipe
 * @param ingredientes raw quantities per batch, in each supply's base unit; empty without recipe
 */
public record ProductoConReceta(Long id, String nombre, boolean activo, Integer rinde,
                                List<CantidadInsumo> ingredientes) {

    public boolean tieneReceta() {
        return rinde != null;
    }
}
