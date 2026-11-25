package com.sanmartin.empanadas_backend.catalogo.internal.application;

import com.sanmartin.empanadas_backend.catalogo.CantidadProducto;
import com.sanmartin.empanadas_backend.catalogo.PrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.PreciosPedidos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Serves order prices to other modules from {@link PreciosCatalogoService#precioOptimo}, the same
 * computation as the catalog's quote. Package-private: others only see the contract.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ConsultaPreciosPedidos implements PreciosPedidos {

    private final PreciosCatalogoService catalogo;

    @Override
    public PrecioOptimo precioDe(List<CantidadProducto> cantidades, boolean usarCombos, LocalDate fecha) {
        return catalogo.precioOptimo(cantidades, usarCombos, fecha);
    }
}
