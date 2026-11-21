package com.sanmartin.empanadas_backend.catalogo.internal.application;

import com.sanmartin.empanadas_backend.catalogo.MargenUnidad;
import com.sanmartin.empanadas_backend.catalogo.MargenesProductos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Serves product margins to other modules from {@link PreciosCatalogoService#margenes()}, so the tarifa
 * of each product is resolved in one place. Package-private: others only see the contract.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ConsultaMargenesProductos implements MargenesProductos {

    private final PreciosCatalogoService catalogo;

    @Override
    public List<MargenUnidad> margenesPorUnidad() {
        return catalogo.margenes().productos().stream()
                .map(p -> new MargenUnidad(p.productoId(), p.nombre(), p.precioUnidad(), p.costoUnidad(),
                        p.margen() == null ? null : p.margen().unidad()))
                .toList();
    }
}
