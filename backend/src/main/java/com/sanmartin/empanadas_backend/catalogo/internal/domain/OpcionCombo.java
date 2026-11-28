package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import java.util.Set;

/** An active combo as the optimiser sees it: {@code cantidad} empanadas of the admitted tarifas at {@code precio}. */
public record OpcionCombo(Long comboId, int cantidad, long precio, Set<Long> tarifaIds) {

    public OpcionCombo {
        tarifaIds = Set.copyOf(tarifaIds);
    }
}
