package com.sanmartin.empanadas_backend.catalogo.internal.application;

import com.sanmartin.empanadas_backend.catalogo.internal.domain.AsignacionTarifa;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.Tarifa;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.AsignacionTarifaRepository;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.TarifaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reads the tarifas and the tarifa of each product, for the catalog and its prices. */
@Component
@RequiredArgsConstructor
class TarifasDeProductos {

    private final TarifaRepository tarifas;
    private final AsignacionTarifaRepository asignaciones;

    Map<Long, Tarifa> tarifasPorId() {
        return tarifas.findAll().stream().collect(Collectors.toMap(Tarifa::getId, Function.identity()));
    }

    /** Assigned tarifa, or Común when the product has no row. */
    Function<Long, Tarifa> tarifaDeProducto(Map<Long, Tarifa> porId) {
        Map<Long, Long> asignadas = asignaciones.findAll().stream()
                .collect(Collectors.toMap(AsignacionTarifa::getProductoId, AsignacionTarifa::getTarifaId));
        Tarifa comun = porId.values().stream().filter(Tarifa::isComun).findFirst()
                .orElseThrow(() -> new IllegalStateException("Falta la tarifa Común (V14)"));
        return productoId -> {
            Long tarifaId = asignadas.get(productoId);
            return tarifaId == null ? comun : porId.get(tarifaId);
        };
    }
}
