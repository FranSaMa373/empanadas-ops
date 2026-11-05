package com.sanmartin.empanadas_backend.productos.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;
import com.sanmartin.empanadas_backend.productos.ProductoConReceta;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto;
import com.sanmartin.empanadas_backend.productos.internal.domain.Producto;
import com.sanmartin.empanadas_backend.productos.internal.domain.Receta;
import com.sanmartin.empanadas_backend.productos.internal.infrastructure.persistence.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Serves products and recipes to other modules (like ConsultaCostosInsumos in abastecimiento).
 * Package-private: other modules only see the {@link RecetasProductos} contract.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ConsultaRecetasProductos implements RecetasProductos {

    private final ProductoRepository productos;

    @Override
    public Optional<ProductoConReceta> productoDe(Long id) {
        return productos.findConReceta(id).map(ConsultaRecetasProductos::deProducto);
    }

    @Override
    public Map<Long, String> nombresDe(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of(); // nothing to ask: no query
        }
        return productos.findFilas(ids).stream().collect(Collectors.toMap(FilaProducto::id, FilaProducto::nombre));
    }

    private static ProductoConReceta deProducto(Producto producto) {
        Receta receta = producto.getReceta().orElse(null);
        List<CantidadInsumo> ingredientes = receta == null ? List.of()
                : receta.getIngredientes().stream()
                        .map(i -> new CantidadInsumo(i.getInsumoId(), i.getCantidad()))
                        .toList();
        return new ProductoConReceta(producto.getId(), producto.getNombre(), producto.isActivo(),
                receta == null ? null : receta.getRinde(), ingredientes);
    }
}
