package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostosInsumos;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.InsumoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Serves supply costs to other modules. Kept apart from AbastecimientoService: that one holds this
 * module's use cases; this one answers outside callers, and they change for different reasons.
 * Package-private: other modules only see the {@link CostosInsumos} contract.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ConsultaCostosInsumos implements CostosInsumos {

    private final InsumoRepository insumos;

    @Override
    public Map<Long, CostoInsumo> costosDe(Set<Long> insumoIds) {
        if (insumoIds == null || insumoIds.isEmpty()) {
            return Map.of(); // nothing to ask: no query
        }
        return insumos.findCostos(insumoIds).stream()
                .collect(Collectors.toMap(CostoInsumo::id, Function.identity()));
    }
}
