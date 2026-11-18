package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import lombok.Getter;

/**
 * Stock cannot go up for a product without recipe (S7). A 409 like any conflict; it keeps the
 * product's name because a numbered line alone does not say which product it was.
 */
@Getter
public class ProductoSinReceta extends ConflictoException {

    private final String producto;

    public ProductoSinReceta(String producto) {
        super(MensajesStock.SIN_RECETA);
        this.producto = producto;
    }
}
