package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostosInsumos;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.stock.internal.application.query.FilaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.query.MovimientoVista;
import com.sanmartin.empanadas_backend.stock.internal.application.query.OrdenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.MovimientoRepository;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.StockRepository;
import com.sanmartin.empanadas_backend.usuarios.NombresUsuarios;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What the screens read from the stock: balances and pages of the ledger. Read-only, no lock. */
@Service
@Validated
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsultasStock {

    /** Rows per page when the caller does not say. */
    public static final int TAMANIO_PAGINA = 20;
    /** Upper bound: a bigger page is a load risk, not a feature. */
    public static final int TAMANIO_PAGINA_MAXIMO = 100;

    private final StockRepository stocks;
    private final MovimientoRepository movimientos;
    private final CostosInsumos insumos;
    private final RecetasProductos productos;
    private final NombresUsuarios usuarios;

    /**
     * @param ids null = every item of that type with a balance row; otherwise exactly one element
     *            per requested id, ids ascending, 0 for an item without row (a missing row means 0,
     *            so the caller never has to fill the gaps)
     */
    public List<SaldoItem> saldos(@NotNull TipoItem tipo, Set<Long> ids) {
        if (ids == null) {
            return stocks.findSaldos(tipo);
        }
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, BigDecimal> conFila = stocks.findSaldos(tipo, ids).stream()
                .collect(Collectors.toMap(SaldoItem::itemId, SaldoItem::cantidad));
        return new TreeSet<>(ids).stream()
                .map(id -> new SaldoItem(id, conFila.getOrDefault(id, BigDecimal.ZERO)))
                .toList();
    }

    /**
     * One page of the ledger, filtered and sorted in the database. Three queries whatever the page size (page, count and
     * one batch per name source), no entity loaded.
     */
    public Pagina<MovimientoVista> movimientos(
            @NotNull TipoItem tipoItem,
            Long itemId,
            TipoMovimiento tipo,
            OrigenMovimiento origen,
            @NotNull OrdenMovimiento orden,
            @Min(value = 0, message = "La página no puede ser negativa") int pagina,
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1")
            @Max(value = TAMANIO_PAGINA_MAXIMO, message = "El tamaño de página no puede superar " + TAMANIO_PAGINA_MAXIMO)
            int tamanio) {
        Page<FilaMovimiento> filas = movimientos.search(tipoItem, itemId, tipo, origen,
                PageRequest.of(pagina, tamanio, orden.sort()));
        Set<Long> itemIds = filas.getContent().stream().map(FilaMovimiento::itemId).collect(Collectors.toSet());
        Set<Long> usuarioIds = filas.getContent().stream().map(FilaMovimiento::registradoPor).collect(Collectors.toSet());

        Map<Long, CostoInsumo> datosInsumos = tipoItem == TipoItem.INSUMO ? insumos.costosDe(itemIds) : Map.of();
        Map<Long, String> nombresProductos = tipoItem == TipoItem.PRODUCTO ? productos.nombresDe(itemIds) : Map.of();
        Map<Long, String> nombresUsuarios = usuarios.nombresDe(usuarioIds);

        return Pagina.de(filas.map(f -> {
            CostoInsumo insumo = datosInsumos.get(f.itemId());
            String item = insumo != null ? insumo.nombre()
                    : nombresProductos.getOrDefault(f.itemId(), desconocido(f.itemId()));
            return new MovimientoVista(f.id(), f.fecha(), f.tipoItem(), f.itemId(), item,
                    insumo == null ? null : insumo.unidadBase(), f.tipo(), f.origen(), f.cantidad(), f.solicitada(),
                    f.saldo(), f.compraId(), f.compraCodigo(), f.loteId(), f.motivo(),
                    nombresUsuarios.getOrDefault(f.registradoPor(), desconocido(f.registradoPor())), f.costoUnitario());
        }));
    }

    /** Names come from other modules; an id they no longer know still shows something. */
    private static String desconocido(Long id) {
        return "#" + id;
    }
}
