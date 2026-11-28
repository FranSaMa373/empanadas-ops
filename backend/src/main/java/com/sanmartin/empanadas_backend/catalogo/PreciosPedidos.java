package com.sanmartin.empanadas_backend.catalogo;

import java.time.LocalDate;
import java.util.List;

/**
 * Public port: what an order costs, applying the active combos automatically so the cheapest price
 * covering it is charged ("si ... hay una oferta que lo abarca deberias tomarla"). Each product is
 * priced with its tarifa (Común when none is assigned).
 */
public interface PreciosPedidos {

    /**
     * @param cantidades empanadas per product; the same product may repeat (they add up)
     * @param usarCombos false = "Quitar combo": everything by unit
     * @param fecha      the order's business day: only the combos valid on its weekday apply (a
     *                   combo without days applies every day); the others are skipped without a warning
     * @throws com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException empty order, a
     *         quantity below 1 or a product that does not exist (400)
     * @throws com.sanmartin.empanadas_backend.shared.exception.ConflictoException an inactive product
     *         or a tarifa without price (409)
     */
    PrecioOptimo precioDe(List<CantidadProducto> cantidades, boolean usarCombos, LocalDate fecha);
}
