package com.sanmartin.empanadas_backend.abastecimiento;

import java.math.BigDecimal;

/**
 * An amount of one supply, as other modules see it.
 *
 * @param cantidad in the supply's base unit (g, ml, u)
 */
public record CantidadInsumo(Long insumoId, BigDecimal cantidad) { }
