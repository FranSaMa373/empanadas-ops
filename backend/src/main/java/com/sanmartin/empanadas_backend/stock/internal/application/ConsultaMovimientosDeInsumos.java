package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.MovimientosDeInsumos;
import com.sanmartin.empanadas_backend.stock.internal.domain.ItemStock;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.MovimientoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/** Answers abastecimiento's {@link MovimientosDeInsumos} port. Package-private: only the contract is public. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ConsultaMovimientosDeInsumos implements MovimientosDeInsumos {

    private final MovimientoRepository movimientos;

    @Override
    public boolean tieneMovimientos(Long insumoId) {
        return movimientos.existsByItem(new ItemStock(TipoItem.INSUMO, insumoId));
    }

    @Override
    public Set<Long> conMovimientos(Set<Long> insumoIds) {
        if (insumoIds == null || insumoIds.isEmpty()) {
            return Set.of(); // nothing to ask: no query
        }
        return movimientos.itemsConMovimientos(TipoItem.INSUMO, insumoIds);
    }
}
