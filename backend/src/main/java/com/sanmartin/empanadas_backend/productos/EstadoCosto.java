package com.sanmartin.empanadas_backend.productos;

/** Whether a product's direct cost can be stated. */
public enum EstadoCosto {
    /** The product has no recipe yet. */
    SIN_RECETA,
    /** Some supply in the recipe was never bought: any number would be lower than the real one. */
    INCOMPLETO,
    /** Every supply has a cost. */
    COMPLETO
}
