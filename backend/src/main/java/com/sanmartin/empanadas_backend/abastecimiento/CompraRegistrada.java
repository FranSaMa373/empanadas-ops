package com.sanmartin.empanadas_backend.abastecimiento;

import java.util.List;

/**
 * A new purchase was registered. Published inside the purchase's transaction: a synchronous
 * listener that fails rolls the purchase back.
 *
 * @param codigo    "CO-12"
 * @param usuarioId who registered it
 * @param lineas    one per supply, in its base unit
 */
public record CompraRegistrada(Long compraId, String codigo, Long usuarioId, List<CantidadInsumo> lineas) { }
