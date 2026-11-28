package com.sanmartin.empanadas_backend.productos.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostosInsumos;
import com.sanmartin.empanadas_backend.productos.internal.application.command.DefinirReceta;
import com.sanmartin.empanadas_backend.productos.internal.application.query.EstadoProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.FilaProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.LineaCosto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.OrdenProducto;
import com.sanmartin.empanadas_backend.productos.internal.application.query.ProductoDetalle;
import com.sanmartin.empanadas_backend.productos.internal.application.query.ProductoResumen;
import com.sanmartin.empanadas_backend.productos.internal.domain.CostoReceta;
import com.sanmartin.empanadas_backend.productos.internal.domain.IngredienteReceta;
import com.sanmartin.empanadas_backend.productos.internal.domain.LineaReceta;
import com.sanmartin.empanadas_backend.productos.internal.domain.Producto;
import com.sanmartin.empanadas_backend.productos.internal.domain.Receta;
import com.sanmartin.empanadas_backend.productos.internal.infrastructure.persistence.ProductoRepository;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.shared.persistence.PatronBusqueda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Use cases of products and recipes. Costs are never stored: they are computed on every read from
 * the supplies' current cost, asked in ONE batch to abastecimiento through its public API.
 */
@Service
@Validated
@RequiredArgsConstructor
public class ProductosService {

    /** Rows per page when the caller does not say. */
    public static final int TAMANIO_PAGINA = 20;
    /** Upper bound: a bigger page is a load risk, not a feature. */
    public static final int TAMANIO_PAGINA_MAXIMO = 100;

    private static final String EDICION_CONCURRENTE =
            "Otra persona modificó este producto mientras lo editabas. Recargá y volvé a intentar.";

    private final ProductoRepository productos;
    private final CostosInsumos costos;
    private final Clock clock;

    // ---------- commands ----------

    /**
     * The new product goes last in the comanda. Two creations at the same time may get the same
     * position: harmless, ties sort by name, and the next reorder renumbers them.
     *
     * @param nombreCorto abbreviation for the comanda; null or blank = none
     */
    @Transactional
    public ProductoDetalle crearProducto(@NotBlank(message = "El nombre es obligatorio") String nombre, String nombreCorto) {
        if (productos.existsByNombreIgnoreCase(nombre.strip())) {
            throw nombreDuplicado(nombre);
        }
        Producto producto = new Producto(nombre, nombreCorto, productos.nextOrdenComanda());
        try {
            return detalleDe(productos.saveAndFlush(producto));
        } catch (DataIntegrityViolationException e) {
            // Two requests passed the exists check at the same time; the unique index stopped this one.
            throw nombreDuplicado(nombre);
        }
    }

    /**
     * @param nombreCorto replaces the current one; null or blank = none (the comanda prints the name)
     * @param version     the version the client read; a different one means someone else changed it (409)
     */
    @Transactional
    public ProductoDetalle renameProducto(@NotNull Long productoId,
                                          @NotBlank(message = "El nombre es obligatorio") String nombre,
                                          String nombreCorto,
                                          @NotNull(message = "Falta la versión") Long version) {
        Producto producto = cargar(productoId, version);
        if (productos.existsByNombreIgnoreCaseAndIdNot(nombre.strip(), productoId)) {
            throw nombreDuplicado(nombre);
        }
        producto.rename(nombre, nombreCorto);
        try {
            return detalleDe(productos.saveAndFlush(producto));
        } catch (DataIntegrityViolationException e) {
            throw nombreDuplicado(nombre);
        }
    }

    @Transactional
    public void desactivarProducto(@NotNull Long productoId) {
        cargar(productoId).deactivate();
    }

    @Transactional
    public void reactivarProducto(@NotNull Long productoId) {
        cargar(productoId).activate();
    }

    /**
     * The whole comanda order: every active product exactly once, first to last (400 otherwise,
     * nothing changes). Inactive products are numbered after them, keeping their relative order,
     * so a reactivated product shows up last. Only products whose position changes get a new version.
     */
    @Transactional
    public void ordenarComanda(@NotNull(message = "Faltan los productos") List<@NotNull Long> ids) {
        List<Producto> todos = productos.findAllEnOrdenDeComanda();
        Map<Long, Producto> activos = new LinkedHashMap<>();
        todos.stream().filter(Producto::isActivo).forEach(p -> activos.put(p.getId(), p));
        Set<Long> vistos = new HashSet<>();
        for (Long id : ids) {
            if (!vistos.add(id)) {
                throw new DatoInvalidoException("El producto %d aparece más de una vez".formatted(id));
            }
        }
        for (Long id : ids) {
            if (!activos.containsKey(id)) {
                throw new DatoInvalidoException("El producto %d no existe o está inactivo".formatted(id));
            }
        }
        for (Producto activo : activos.values()) {
            if (!vistos.contains(activo.getId())) {
                throw new DatoInvalidoException(
                        "Falta el producto '%s' en el orden de la comanda".formatted(activo.getNombre()));
            }
        }
        int orden = 1;
        for (Long id : ids) {
            activos.get(id).moveInComanda(orden++);
        }
        for (Producto producto : todos) {
            if (!producto.isActivo()) {
                producto.moveInComanda(orden++);
            }
        }
    }

    /**
     * Creates or replaces the recipe. A supply never bought is fine (the cost shows as incomplete);
     * an unknown one is a 400 and an inactive one a 409.
     */
    @Transactional
    public ProductoDetalle defineReceta(@NotNull Long productoId, @NotNull @Valid DefinirReceta cmd) {
        Producto producto = cargar(productoId, cmd.version());
        Set<Long> ids = cmd.ingredientes().stream().map(DefinirReceta.Ingrediente::insumoId).collect(Collectors.toSet());
        Map<Long, CostoInsumo> insumos = costos.costosDe(ids);
        for (DefinirReceta.Ingrediente ingrediente : cmd.ingredientes()) {
            CostoInsumo insumo = insumos.get(ingrediente.insumoId());
            if (insumo == null) {
                throw new DatoInvalidoException("No existe el insumo %d".formatted(ingrediente.insumoId()));
            }
            if (!insumo.activo()) {
                throw new ConflictoException("El insumo '%s' está inactivo".formatted(insumo.nombre()));
            }
        }
        List<LineaReceta> lineas = cmd.ingredientes().stream()
                .map(i -> new LineaReceta(i.insumoId(), i.cantidad()))
                .toList();
        producto.defineReceta(cmd.rinde(), lineas, clock.instant());
        return detalleDe(productos.saveAndFlush(producto)); // flush: the response carries the new version
    }

    @Transactional
    public ProductoDetalle removeReceta(@NotNull Long productoId, @NotNull(message = "Falta la versión") Long version) {
        Producto producto = cargar(productoId, version);
        producto.removeReceta(clock.instant());
        return detalleDe(productos.saveAndFlush(producto));
    }

    // ---------- queries ----------

    /**
     * Three queries whatever the page size: the page, the ingredients of that page, and one batch
     * call for their supply costs. No recipe entity is loaded and no SQL reaches into abastecimiento.
     */
    @Transactional(readOnly = true)
    public Pagina<ProductoResumen> listProductos(
            String texto,
            EstadoProducto estado,
            @NotNull OrdenProducto orden,
            @Min(value = 0, message = "La página no puede ser negativa") int pagina,
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1")
            @Max(value = TAMANIO_PAGINA_MAXIMO, message = "El tamaño de página no puede superar " + TAMANIO_PAGINA_MAXIMO)
            int tamanio) {
        Page<FilaProducto> filas = productos.search(
                (estado == null ? EstadoProducto.ACTIVOS : estado).comoActivo(),
                PatronBusqueda.contiene(texto),
                PageRequest.of(pagina, tamanio, orden.sort()));
        List<Long> ids = filas.getContent().stream().map(FilaProducto::id).toList();
        Map<Long, List<LineaCosto>> lineasPorProducto = ids.isEmpty() ? Map.of()
                : productos.findLineasDeCosto(ids).stream().collect(Collectors.groupingBy(LineaCosto::productoId));
        Map<Long, CostoInsumo> insumos = costos.costosDe(lineasPorProducto.values().stream()
                .flatMap(List::stream).map(LineaCosto::insumoId).collect(Collectors.toSet()));

        return Pagina.de(filas.map(fila -> resumenDe(fila, lineasPorProducto.getOrDefault(fila.id(), List.of()), insumos)));
    }

    @Transactional(readOnly = true)
    public ProductoDetalle getProducto(@NotNull Long productoId) {
        return detalleDe(cargar(productoId));
    }

    // ---------- helpers ----------

    private Producto cargar(Long productoId) {
        return productos.findConReceta(productoId)
                .orElseThrow(() -> new NoEncontradoException("No existe el producto %d".formatted(productoId)));
    }

    /**
     * Loads and checks the version the client read. A change that slips in between this check and
     * the flush is still caught by @Version (ObjectOptimisticLockingFailureException, also a 409).
     */
    private Producto cargar(Long productoId, long version) {
        Producto producto = cargar(productoId);
        if (producto.getVersion() != version) {
            throw new ConflictoException(EDICION_CONCURRENTE);
        }
        return producto;
    }

    private static ProductoResumen resumenDe(FilaProducto fila, List<LineaCosto> lineas, Map<Long, CostoInsumo> insumos) {
        CostoReceta costo = CalculoCostos.costoDe(lineas, insumos);
        return new ProductoResumen(fila.id(), fila.nombre(), fila.nombreCorto(), fila.ordenComanda(), fila.activo(), lineas.size(),
                costo.estado(), costo.centavosPorUnidad(), costo.insumosSinCosto());
    }

    private ProductoDetalle detalleDe(Producto producto) {
        Receta receta = producto.getReceta().orElse(null);
        if (receta == null) {
            CostoReceta sin = CostoReceta.sinReceta();
            return new ProductoDetalle(producto.getId(), producto.getNombre(), producto.getNombreCorto(),
                    producto.getOrdenComanda(), producto.isActivo(), producto.getVersion(),
                    null, producto.getRecetaActualizadaEn(), sin.estado(), sin.centavosPorUnidad(), sin.insumosSinCosto());
        }
        List<IngredienteReceta> ingredientes = receta.getIngredientes();
        Map<Long, CostoInsumo> insumos = costos.costosDe(
                ingredientes.stream().map(IngredienteReceta::getInsumoId).collect(Collectors.toSet()));
        CostoReceta costo = CostoReceta.de(receta.getRinde(),
                ingredientes.stream().map(i -> new LineaReceta(i.getInsumoId(), i.getCantidad())).toList(),
                insumoId -> CalculoCostos.costoUnitario(insumos, insumoId));
        List<ProductoDetalle.Ingrediente> lineas = ingredientes.stream()
                .map(i -> ingredienteDe(i, insumos.get(i.getInsumoId())))
                .toList();
        return new ProductoDetalle(producto.getId(), producto.getNombre(), producto.getNombreCorto(),
                producto.getOrdenComanda(), producto.isActivo(), producto.getVersion(),
                new ProductoDetalle.Receta(receta.getRinde(), lineas), producto.getRecetaActualizadaEn(),
                costo.estado(), costo.centavosPorUnidad(), costo.insumosSinCosto());
    }

    private static ProductoDetalle.Ingrediente ingredienteDe(IngredienteReceta ingrediente, CostoInsumo insumo) {
        if (insumo == null) {
            // Supplies are never hard-deleted and the recipe only accepts existing ones.
            throw new IllegalStateException("La receta usa el insumo %d, que no existe".formatted(ingrediente.getInsumoId()));
        }
        Long subtotal = insumo.costoUnitario() == null ? null
                : ingrediente.getCantidad().multiply(insumo.costoUnitario())
                        .setScale(0, RoundingMode.HALF_EVEN).longValueExact();
        return new ProductoDetalle.Ingrediente(insumo.id(), insumo.nombre(), insumo.unidadBase(),
                ingrediente.getCantidad(), insumo.costoUnitario(), subtotal, insumo.activo());
    }

    private static ConflictoException nombreDuplicado(String nombre) {
        return new ConflictoException("Ya existe un producto llamado '%s'".formatted(nombre.strip()));
    }
}
