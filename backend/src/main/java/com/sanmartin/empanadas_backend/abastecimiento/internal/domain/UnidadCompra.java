package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;

import java.math.BigDecimal;

/** Unit a purchase is entered in; each one knows its base unit and conversion factor. */
public enum UnidadCompra {
    KILOGRAMO(UnidadBase.GRAMO, 1000),
    GRAMO(UnidadBase.GRAMO, 1),
    LITRO(UnidadBase.MILILITRO, 1000),
    MILILITRO(UnidadBase.MILILITRO, 1),
    UNIDAD(UnidadBase.UNIDAD, 1);

    private final UnidadBase base;
    private final BigDecimal factor;

    UnidadCompra(UnidadBase base, int factor) {
        this.base = base;
        this.factor = BigDecimal.valueOf(factor);
    }

    public BigDecimal aUnidadBase(BigDecimal cantidad, UnidadBase destino) {
        if (base != destino) {
            throw new DatoInvalidoException(
                    "No se puede comprar en %s un insumo que se mide en %s".formatted(this, destino));
        }
        return cantidad.multiply(factor);
    }
}
