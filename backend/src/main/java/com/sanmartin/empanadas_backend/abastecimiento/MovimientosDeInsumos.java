package com.sanmartin.empanadas_backend.abastecimiento;

import java.util.Set;

/**
 * Port defined here and implemented by the stock module: abastecimiento needs to know whether a
 * supply's stock was ever moved, but asking stock directly would be a dependency cycle
 * (stock already depends on abastecimiento).
 */
public interface MovimientosDeInsumos {

    /** Whether the supply has any stock movement (an adjustment counts even without purchases). */
    boolean tieneMovimientos(Long insumoId);

    /** The ids, among {@code insumoIds}, of the supplies with any stock movement (one query for a whole list). */
    Set<Long> conMovimientos(Set<Long> insumoIds);
}
