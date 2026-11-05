package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CompraAnulada;
import com.sanmartin.empanadas_backend.abastecimiento.CompraCorregida;
import com.sanmartin.empanadas_backend.abastecimiento.CompraRegistrada;
import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostosInsumos;
import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.productos.ProductoConReceta;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.stock.internal.application.query.FilaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.query.MovimientoVista;
import com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.ItemStock;
import com.sanmartin.empanadas_backend.stock.internal.domain.Movimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Saldo;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.MovimientoRepository;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.SaldoRepository;
import com.sanmartin.empanadas_backend.usuarios.NombresUsuarios;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Use cases of the stock ledger, the same for supplies and empanadas. Every change locks the
 * balance row, applies it to the {@link Saldo} and writes one {@link Movimiento} built from the
 * result, in one transaction. Locks are always taken PRODUCTO before INSUMO, ids ascending.
 */
@Service
@Validated
@RequiredArgsConstructor
public class StockService {

    /** Rows per page when the caller does not say. */
    public static final int TAMANIO_PAGINA = 20;
    /** Upper bound: a bigger page is a load risk, not a feature. */
    public static final int TAMANIO_PAGINA_MAXIMO = 100;

    private static final String SIN_RECETA = "No se puede agregar stock a un producto sin receta";
    /** Supply quantities needed by a batch are rounded once, to the scale of the columns. */
    private static final int ESCALA = 4;

    private final SaldoRepository saldos;
    private final MovimientoRepository movimientos;
    private final CostosInsumos insumos;
    private final RecetasProductos productos;
    private final NombresUsuarios usuarios;
    private final Clock clock;

    // ---------- purchases (events from abastecimiento, same transaction) ----------

    @Transactional
    public void registrarCompra(@NotNull CompraRegistrada compra) {
        Map<Long, Saldo> bloqueados = bloquear(TipoItem.INSUMO, idsDe(compra.lineas()));
        for (CantidadInsumo linea : compra.lineas()) {
            Saldo saldo = bloqueados.get(linea.insumoId());
            saldo.ingresar(linea.cantidad());
            guardar(movimiento(saldo, TipoMovimiento.INGRESO, OrigenMovimiento.COMPRA, linea.cantidad(), compra.usuarioId())
                    .compraId(compra.compraId()).compraCodigo(compra.codigo()));
        }
    }

    /** Inverse movements, stopping at zero: the stock may already have been used. */
    @Transactional
    public void anularCompra(@NotNull CompraAnulada compra) {
        Map<Long, Saldo> bloqueados = bloquear(TipoItem.INSUMO, idsDe(compra.lineas()));
        for (CantidadInsumo linea : compra.lineas()) {
            egresarCompra(bloqueados.get(linea.insumoId()), linea.cantidad(), OrigenMovimiento.ANULACION_COMPRA,
                    compra.compraId(), compra.codigo(), compra.usuarioId());
        }
    }

    /**
     * ONE net movement per supply (new − old), never "undo then redo": with a floor at zero,
     * undoing first would lose what was already used (1 −5→0 +7 = 7 instead of 3).
     */
    @Transactional
    public void corregirCompra(@NotNull CompraCorregida compra) {
        Map<Long, BigDecimal> anteriores = porInsumo(compra.anteriores());
        Map<Long, BigDecimal> nuevas = porInsumo(compra.nuevas());
        Set<Long> ids = new TreeSet<>(anteriores.keySet());
        ids.addAll(nuevas.keySet());
        Map<Long, Saldo> bloqueados = bloquear(TipoItem.INSUMO, ids);
        for (Long insumoId : ids) {
            BigDecimal delta = nuevas.getOrDefault(insumoId, BigDecimal.ZERO)
                    .subtract(anteriores.getOrDefault(insumoId, BigDecimal.ZERO));
            Saldo saldo = bloqueados.get(insumoId);
            if (delta.signum() > 0) {
                saldo.ingresar(delta);
                guardar(movimiento(saldo, TipoMovimiento.INGRESO, OrigenMovimiento.CORRECCION_COMPRA, delta, compra.usuarioId())
                        .compraId(compra.compraId()).compraCodigo(compra.codigo()));
            } else if (delta.signum() < 0) {
                egresarCompra(saldo, delta.negate(), OrigenMovimiento.CORRECCION_COMPRA,
                        compra.compraId(), compra.codigo(), compra.usuarioId());
            }
        }
    }

    // ---------- manual commands (supplies and empanadas) ----------

    /** "Gasté X": blocked, not floored, when the stock does not cover it. */
    @Transactional
    public SaldoItem egresar(@NotNull TipoItem tipo, @NotNull Long itemId,
                             @NotNull @Positive(message = "La cantidad debe ser mayor a cero") BigDecimal cantidad,
                             @Size(max = 200, message = "El motivo admite hasta 200 caracteres") String motivo,
                             @NotNull Long usuarioId) {
        Item item = cargar(tipo, itemId);
        item.exigirCantidadValida(cantidad);
        Saldo saldo = bloquear(tipo, itemId);
        if (!saldo.alcanza(cantidad)) {
            throw new ConflictoException("No hay stock suficiente de '%s': hay %s y se quieren egresar %s"
                    .formatted(item.nombre(), item.formato(saldo.getCantidad()), item.formato(cantidad)));
        }
        saldo.egresar(cantidad);
        guardar(movimiento(saldo, TipoMovimiento.EGRESO, OrigenMovimiento.EGRESO_MANUAL, cantidad.negate(), usuarioId)
                .motivo(motivo));
        return saldoDe(saldo);
    }

    /**
     * Sets the balance to what the user counted, recording the signed difference.
     *
     * @param visto the balance the user saw when they started editing; a different current one is a 409
     */
    @Transactional
    public SaldoItem ajustar(@NotNull TipoItem tipo, @NotNull Long itemId,
                             @NotNull @PositiveOrZero(message = "El stock contado no puede ser negativo") BigDecimal contado,
                             @NotNull @PositiveOrZero BigDecimal visto,
                             @NotNull Long usuarioId) {
        Item item = cargar(tipo, itemId);
        item.exigirCantidadValida(contado);
        Saldo saldo = bloquear(tipo, itemId);
        if (saldo.getCantidad().compareTo(visto) != 0) {
            throw new ConflictoException(
                    "El stock de '%s' cambió mientras lo editabas: ahora hay %s. Revisá el número y volvé a intentar."
                            .formatted(item.nombre(), item.formato(saldo.getCantidad())));
        }
        if (contado.compareTo(saldo.getCantidad()) == 0) {
            return saldoDe(saldo); // nothing changed: no movement
        }
        if (contado.compareTo(saldo.getCantidad()) > 0 && !item.puedeSumar()) {
            throw new ConflictoException(SIN_RECETA);
        }
        BigDecimal delta = saldo.ajustar(contado);
        guardar(movimiento(saldo, TipoMovimiento.AJUSTE, OrigenMovimiento.AJUSTE, delta, usuarioId));
        return saldoDe(saldo);
    }

    /**
     * Empanadas in. With {@code usarInsumos} the recipe's supplies are spent in the same
     * transaction (cantidad_receta × N / rinde each); if any of them is short nothing is saved and
     * the user can uncheck the box to load the empanadas anyway.
     */
    @Transactional
    public SaldoItem ingresarProducto(@NotNull Long productoId,
                                      @NotNull @Positive(message = "La cantidad debe ser mayor a cero") BigDecimal cantidad,
                                      boolean usarInsumos,
                                      @NotNull Long usuarioId) {
        ProductoConReceta producto = producto(productoId);
        exigirEntera(cantidad);
        if (!producto.tieneReceta()) {
            throw new ConflictoException(SIN_RECETA);
        }
        if (!usarInsumos) {
            Saldo saldo = bloquear(TipoItem.PRODUCTO, productoId);
            saldo.ingresar(cantidad);
            guardar(movimiento(saldo, TipoMovimiento.INGRESO, OrigenMovimiento.INGRESO_MANUAL, cantidad, usuarioId));
            return saldoDe(saldo);
        }

        Map<Long, BigDecimal> necesarios = necesariosPara(producto, cantidad);
        Saldo saldoProducto = bloquear(TipoItem.PRODUCTO, productoId); // PRODUCTO before INSUMO
        Map<Long, Saldo> saldosInsumos = bloquear(TipoItem.INSUMO, necesarios.keySet());
        Map<Long, CostoInsumo> datos = insumos.costosDe(necesarios.keySet());
        String lote = "%s × %s".formatted(cantidad.stripTrailingZeros().toPlainString(), producto.nombre());

        List<String> faltantes = new ArrayList<>();
        necesarios.forEach((insumoId, necesario) -> {
            Saldo saldo = saldosInsumos.get(insumoId);
            if (!saldo.alcanza(necesario)) {
                CostoInsumo insumo = insumoDeReceta(datos, insumoId);
                String unidad = unidad(insumo.unidadBase());
                faltantes.add("%s (se necesitan %s, hay %s)".formatted(insumo.nombre(),
                        formato(necesario, unidad), formato(saldo.getCantidad(), unidad)));
            }
        });
        if (!faltantes.isEmpty()) {
            throw new ConflictoException("No alcanzan los insumos para %s: %s. Si querés cargarlas igual, destildá \"Usar insumos actuales\"."
                    .formatted(lote, String.join("; ", faltantes)));
        }

        saldoProducto.ingresar(cantidad);
        Movimiento ingreso = guardar(movimiento(saldoProducto, TipoMovimiento.INGRESO, OrigenMovimiento.PRODUCCION,
                cantidad, usuarioId));
        necesarios.forEach((insumoId, necesario) -> {
            Saldo saldo = saldosInsumos.get(insumoId);
            saldo.egresar(necesario);
            guardar(movimiento(saldo, TipoMovimiento.EGRESO, OrigenMovimiento.CONSUMO_PRODUCCION, necesario.negate(), usuarioId)
                    .loteId(ingreso.getId()).motivo(lote));
        });
        return saldoDe(saldoProducto);
    }

    // ---------- queries ----------

    /** @param ids null = every item of that type with a balance row; an item without row has 0 */
    @Transactional(readOnly = true)
    public List<SaldoItem> saldos(@NotNull TipoItem tipo, Set<Long> ids) {
        if (ids == null) {
            return saldos.findSaldos(tipo);
        }
        return ids.isEmpty() ? List.of() : saldos.findSaldos(tipo, ids);
    }

    /**
     * One page of the ledger, newest first. Three queries whatever the page size (page, count and
     * one batch per name source), no entity loaded.
     */
    @Transactional(readOnly = true)
    public Pagina<MovimientoVista> movimientos(
            @NotNull TipoItem tipoItem,
            Long itemId,
            TipoMovimiento tipo,
            @Min(value = 0, message = "La página no puede ser negativa") int pagina,
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1")
            @Max(value = TAMANIO_PAGINA_MAXIMO, message = "El tamaño de página no puede superar " + TAMANIO_PAGINA_MAXIMO)
            int tamanio) {
        Page<FilaMovimiento> filas = movimientos.search(tipoItem, itemId, tipo,
                PageRequest.of(pagina, tamanio, Sort.by(Sort.Direction.DESC, "id")));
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
                    nombresUsuarios.getOrDefault(f.registradoPor(), desconocido(f.registradoPor())));
        }));
    }

    // ---------- helpers ----------

    /** What a command needs to know about the item: its name for messages, its unit, its rules. */
    private record Item(TipoItem tipo, String nombre, String unidad, boolean puedeSumar) {

        String formato(BigDecimal cantidad) {
            return StockService.formato(cantidad, unidad);
        }

        /** Empanadas are counted in whole units; supplies accept the columns' 4 decimals. */
        void exigirCantidadValida(BigDecimal cantidad) {
            if (tipo == TipoItem.PRODUCTO) {
                exigirEntera(cantidad);
            }
        }
    }

    private Item cargar(TipoItem tipo, Long itemId) {
        if (tipo == TipoItem.PRODUCTO) {
            ProductoConReceta producto = producto(itemId);
            return new Item(tipo, producto.nombre(), UNIDADES, producto.tieneReceta());
        }
        CostoInsumo insumo = insumos.costosDe(Set.of(itemId)).get(itemId);
        if (insumo == null) {
            throw new NoEncontradoException("No existe el insumo %d".formatted(itemId));
        }
        return new Item(tipo, insumo.nombre(), unidad(insumo.unidadBase()), true);
    }

    private ProductoConReceta producto(Long productoId) {
        return productos.productoDe(productoId)
                .orElseThrow(() -> new NoEncontradoException("No existe el producto %d".formatted(productoId)));
    }

    /** Supply id (ascending) -> quantity N empanadas take: cantidad_receta × N / rinde. */
    private static Map<Long, BigDecimal> necesariosPara(ProductoConReceta producto, BigDecimal cantidad) {
        Map<Long, BigDecimal> necesarios = new TreeMap<>();
        BigDecimal rinde = BigDecimal.valueOf(producto.rinde());
        for (CantidadInsumo ingrediente : producto.ingredientes()) {
            BigDecimal necesario = ingrediente.cantidad().multiply(cantidad).divide(rinde, ESCALA, RoundingMode.HALF_UP);
            if (necesario.signum() > 0) { // a tiny share can round to 0: nothing to spend, no movement
                necesarios.put(ingrediente.insumoId(), necesario);
            }
        }
        return necesarios;
    }

    private static CostoInsumo insumoDeReceta(Map<Long, CostoInsumo> datos, Long insumoId) {
        CostoInsumo insumo = datos.get(insumoId);
        if (insumo == null) {
            // Supplies are never hard-deleted and recipes only accept existing ones.
            throw new IllegalStateException("La receta usa el insumo %d, que no existe".formatted(insumoId));
        }
        return insumo;
    }

    private static void exigirEntera(BigDecimal cantidad) {
        if (cantidad.stripTrailingZeros().scale() > 0) {
            throw new DatoInvalidoException("La cantidad de empanadas debe ser un número entero");
        }
    }

    /** The purchase side of the floor: removes what there is, recording what was asked if it was cut. */
    private void egresarCompra(Saldo saldo, BigDecimal pedido, OrigenMovimiento origen, Long compraId, String codigo,
                               Long usuarioId) {
        BigDecimal quitado = saldo.egresarHastaCero(pedido);
        BigDecimal solicitada = quitado.compareTo(pedido) < 0 ? pedido.negate() : null;
        guardar(movimiento(saldo, TipoMovimiento.EGRESO, origen, quitado.negate(), usuarioId)
                .solicitada(solicitada).compraId(compraId).compraCodigo(codigo));
    }

    private Movimiento.MovimientoBuilder movimiento(Saldo despues, TipoMovimiento tipo, OrigenMovimiento origen,
                                                   BigDecimal cantidad, Long usuarioId) {
        return Movimiento.de().despues(despues).tipo(tipo).origen(origen).cantidad(cantidad)
                .registradoPor(usuarioId).registradoEn(clock.instant());
    }

    private Movimiento guardar(Movimiento.MovimientoBuilder builder) {
        return movimientos.save(builder.build());
    }

    private Saldo bloquear(TipoItem tipo, Long itemId) {
        return bloquear(tipo, List.of(itemId)).get(itemId);
    }

    /** Creates the missing rows at 0, then locks them all, in id order. */
    private Map<Long, Saldo> bloquear(TipoItem tipo, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Set<Long> ordenados = new TreeSet<>(ids);
        ordenados.forEach(id -> saldos.createIfMissing(tipo.name(), id));
        return saldos.lockByIds(tipo, ordenados).stream()
                .collect(Collectors.toMap(s -> s.getItem().getItemId(), Function.identity()));
    }

    private static Set<Long> idsDe(List<CantidadInsumo> lineas) {
        return lineas.stream().map(CantidadInsumo::insumoId).collect(Collectors.toSet());
    }

    /** A supply appears at most once per purchase; summed anyway so a repeat could never be lost. */
    private static Map<Long, BigDecimal> porInsumo(List<CantidadInsumo> lineas) {
        return lineas.stream().collect(Collectors.toMap(CantidadInsumo::insumoId, CantidadInsumo::cantidad, BigDecimal::add));
    }

    private static SaldoItem saldoDe(Saldo saldo) {
        ItemStock item = saldo.getItem();
        return new SaldoItem(item.getItemId(), saldo.getCantidad());
    }

    private static final String UNIDADES = "u";

    private static String unidad(UnidadBase unidadBase) {
        return switch (unidadBase) {
            case GRAMO -> "g";
            case MILILITRO -> "ml";
            case UNIDAD -> UNIDADES;
        };
    }

    /** "1000 g", "416.6667 g", "3 u": no trailing zeros, never scientific notation. */
    private static String formato(BigDecimal cantidad, String unidad) {
        return cantidad.stripTrailingZeros().toPlainString() + " " + unidad;
    }

    /** Names come from other modules; an id they no longer know still shows something. */
    private static String desconocido(Long id) {
        return "#" + id;
    }
}
