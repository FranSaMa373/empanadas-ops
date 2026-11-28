package com.sanmartin.empanadas_backend.productos.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostosInsumos;
import com.sanmartin.empanadas_backend.productos.CostoProducto;
import com.sanmartin.empanadas_backend.productos.ProductoConReceta;
import com.sanmartin.empanadas_backend.productos.ProductoDeComanda;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.LineaCosto;
import com.sanmartin.empanadas_backend.productos.internal.domain.CostoReceta;
import com.sanmartin.empanadas_backend.productos.internal.domain.Producto;
import com.sanmartin.empanadas_backend.productos.internal.domain.Receta;
import com.sanmartin.empanadas_backend.productos.internal.infrastructure.persistence.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Serves products and recipes to other modules (like ConsultaCostosInsumos in abastecimiento).
 * Package-private: other modules only see the {@link RecetasProductos} contract.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ConsultaRecetasProductos implements RecetasProductos {

    private final ProductoRepository productos;
    private final CostosInsumos costos;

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

    @Override
    public Map<Long, CostoProducto> costosDe(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return costosDe(productos.findFilas(ids)).stream()
                .collect(Collectors.toMap(CostoProducto::id, c -> c));
    }

    @Override
    public List<CostoProducto> activosConCosto() {
        return costosDe(productos.findActivas());
    }

    /** One query; {@code orden} is the position in this list, so it is 1..n even when the stored values have gaps. */
    @Override
    public List<ProductoDeComanda> productosDeComanda() {
        List<FilaProducto> filas = productos.findComanda();
        return IntStream.range(0, filas.size()).mapToObj(i -> {
            FilaProducto fila = filas.get(i);
            String corto = fila.nombreCorto() == null ? fila.nombre() : fila.nombreCorto();
            return new ProductoDeComanda(fila.id(), fila.nombre(), corto, i + 1);
        }).toList();
    }

    /** Same three queries as the product list: rows, their cost lines, one batch of supply costs. */
    private List<CostoProducto> costosDe(List<FilaProducto> filas) {
        if (filas.isEmpty()) {
            return List.of();
        }
        Map<Long, List<LineaCosto>> lineasPorProducto = productos
                .findLineasDeCosto(filas.stream().map(FilaProducto::id).toList()).stream()
                .collect(Collectors.groupingBy(LineaCosto::productoId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, CostoInsumo> insumos = costos.costosDe(lineasPorProducto.values().stream()
                .flatMap(List::stream).map(LineaCosto::insumoId).collect(Collectors.toSet()));
        return filas.stream().map(fila -> {
            CostoReceta costo = CalculoCostos.costoDe(lineasPorProducto.getOrDefault(fila.id(), List.of()), insumos);
            return new CostoProducto(fila.id(), fila.nombre(), fila.activo(), costo.estado(), costo.centavosPorUnidad());
        }).toList();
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
