package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.productos.ProductoConReceta;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;

import java.math.BigDecimal;

/**
 * What a command needs to know about the item of a line: its name for messages, its unit, its rules.
 *
 * @param producto the empanada and its recipe; null for a supply
 */
record ItemDeLinea(TipoItem tipo, Long id, String nombre, String unidad, ProductoConReceta producto) {

    static ItemDeLinea de(ProductoConReceta producto) {
        return new ItemDeLinea(TipoItem.PRODUCTO, producto.id(), producto.nombre(), MensajesStock.UNIDADES, producto);
    }

    static ItemDeLinea de(Long insumoId, CostoInsumo insumo) {
        return new ItemDeLinea(TipoItem.INSUMO, insumoId, insumo.nombre(), MensajesStock.unidad(insumo.unidadBase()), null);
    }

    /** Only a product without recipe cannot go up. */
    boolean puedeSumar() {
        return producto == null || producto.tieneReceta();
    }

    String formato(BigDecimal cantidad) {
        return MensajesStock.formato(cantidad, unidad);
    }

    /** Empanadas are counted in whole units; supplies accept the columns' 4 decimals. */
    void exigirCantidadValida(BigDecimal cantidad) {
        if (tipo == TipoItem.PRODUCTO && cantidad.stripTrailingZeros().scale() > 0) {
            throw new DatoInvalidoException("La cantidad de empanadas debe ser un número entero");
        }
    }
}
