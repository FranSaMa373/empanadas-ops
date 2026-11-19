package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.MovimientosDeInsumos;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.CompraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

/**
 * Tells the screens, for a whole list at once, which supplies can no longer change their unit, so
 * the edit form can grey the unit out instead of letting the owner hit a 409. Two batch queries,
 * no N+1. A hint only: {@link AbastecimientoService#updateInsumo} keeps the authoritative check
 * (under the row lock) and must change together with this class.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UnidadesFijas {

    private final CompraRepository compras;
    private final MovimientosDeInsumos movimientosDeStock;

    /** The ids, among {@code insumoIds}, with a purchase line (valid or voided) or a stock movement. */
    public Set<Long> entre(Set<Long> insumoIds) {
        if (insumoIds == null || insumoIds.isEmpty()) {
            return Set.of(); // nothing to ask: no query
        }
        Set<Long> fijas = new HashSet<>(compras.insumosConItems(insumoIds));
        fijas.addAll(movimientosDeStock.conMovimientos(insumoIds));
        return fijas;
    }
}
