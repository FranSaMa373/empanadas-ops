package com.sanmartin.empanadas_backend.productos.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.productos.internal.application.query.LineaCosto;
import com.sanmartin.empanadas_backend.productos.internal.domain.CostoReceta;
import com.sanmartin.empanadas_backend.productos.internal.domain.LineaReceta;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** The cost of a product from its cost projection; shared by the list and the public port. */
final class CalculoCostos {

    private CalculoCostos() {
    }

    /** @param lineas the product's ingredients; empty = no recipe */
    static CostoReceta costoDe(List<LineaCosto> lineas, Map<Long, CostoInsumo> insumos) {
        if (lineas.isEmpty()) {
            return CostoReceta.sinReceta();
        }
        return CostoReceta.de(lineas.getFirst().rinde(),
                lineas.stream().map(l -> new LineaReceta(l.insumoId(), l.cantidad())).toList(),
                insumoId -> costoUnitario(insumos, insumoId));
    }

    static BigDecimal costoUnitario(Map<Long, CostoInsumo> insumos, Long insumoId) {
        CostoInsumo insumo = insumos.get(insumoId);
        return insumo == null ? null : insumo.costoUnitario();
    }
}
