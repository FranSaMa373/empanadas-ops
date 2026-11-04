package com.sanmartin.empanadas_backend.abastecimiento;

import java.util.Map;
import java.util.Set;

/** Public read port: other modules ask for supply costs through this contract, never through the entities. */
public interface CostosInsumos {

    /** Batch lookup by id. Unknown ids are absent from the result; inactive supplies are included. */
    Map<Long, CostoInsumo> costosDe(Set<Long> insumoIds);
}
