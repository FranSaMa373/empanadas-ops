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
import com.sanmartin.empanadas_backend.stock.internal.application.command.LineaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.command.Operacion;
import com.sanmartin.empanadas_backend.stock.internal.application.query.FilaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.query.MovimientoVista;
import com.sanmartin.empanadas_backend.stock.internal.application.query.OrdenMovimiento;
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
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Supplier;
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
    /** Most lines one "Nuevo movimiento" may carry, for the same reason. */
    public static final int MAXIMO_LINEAS = 100;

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

    /** "Me prestaron X": supplies in by hand, without a purchase. */
    @Transactional
    public SaldoItem ingresarInsumo(@NotNull Long insumoId,
                                    @NotNull @Positive(message = "La cantidad debe ser mayor a cero") BigDecimal cantidad,
                                    @Size(max = 200, message = "El motivo admite hasta 200 caracteres") String motivo,
                                    @NotNull Long usuarioId) {
        return uno(TipoItem.INSUMO, new LineaMovimiento(insumoId, Operacion.INGRESO, cantidad, null, motivo, false),
                usuarioId);
    }

    /** "Gasté X": blocked, not floored, when the stock does not cover it. */
    @Transactional
    public SaldoItem egresar(@NotNull TipoItem tipo, @NotNull Long itemId,
                             @NotNull @Positive(message = "La cantidad debe ser mayor a cero") BigDecimal cantidad,
                             @Size(max = 200, message = "El motivo admite hasta 200 caracteres") String motivo,
                             @NotNull Long usuarioId) {
        return uno(tipo, new LineaMovimiento(itemId, Operacion.EGRESO, cantidad, null, motivo, false), usuarioId);
    }

    /**
     * Sets the balance to what the user counted, recording the difference as an INGRESO or an
     * EGRESO with origin AJUSTE.
     *
     * @param visto the balance the user saw when they started editing; a different current one is a 409
     */
    @Transactional
    public SaldoItem ajustar(@NotNull TipoItem tipo, @NotNull Long itemId,
                             @NotNull @PositiveOrZero(message = "El stock contado no puede ser negativo") BigDecimal contado,
                             @NotNull @PositiveOrZero BigDecimal visto,
                             @NotNull Long usuarioId) {
        return uno(tipo, new LineaMovimiento(itemId, Operacion.AJUSTE, contado, visto, null, false), usuarioId);
    }

    /**
     * Empanadas in. With {@code usarInsumos} the recipe's supplies are spent in the same
     * transaction (cantidad_receta × N / rinde each); if any of them is short nothing is saved and
     * the user can uncheck the box to load the empanadas anyway.
     *
     * @param motivo stored on the empanadas' movement; the supplies spent say "N × name"
     */
    @Transactional
    public SaldoItem ingresarProducto(@NotNull Long productoId,
                                      @NotNull @Positive(message = "La cantidad debe ser mayor a cero") BigDecimal cantidad,
                                      boolean usarInsumos,
                                      @Size(max = 200, message = "El motivo admite hasta 200 caracteres") String motivo,
                                      @NotNull Long usuarioId) {
        return uno(TipoItem.PRODUCTO,
                new LineaMovimiento(productoId, Operacion.INGRESO, cantidad, null, motivo, usarInsumos), usuarioId);
    }

    /**
     * The "Nuevo movimiento" dialog: several items of one type, all or nothing. Every balance
     * involved (the lines' items and the supplies their recipes spend) is locked first; then the
     * lines apply in order, so a later line sees what the earlier ones left. Errors name their line.
     *
     * @return the resulting balance of each line's item, in line order
     */
    @Transactional
    public List<SaldoItem> registrar(@NotNull TipoItem tipo,
                                     @NotNull
                                     @Size(min = 1, max = MAXIMO_LINEAS, message = "Cargá entre 1 y " + MAXIMO_LINEAS + " líneas")
                                     List<@NotNull @Valid LineaMovimiento> lineas,
                                     @NotNull Long usuarioId) {
        return aplicar(tipo, lineas, usuarioId, true);
    }

    private SaldoItem uno(TipoItem tipo, LineaMovimiento linea, Long usuarioId) {
        return aplicar(tipo, List.of(linea), usuarioId, false).getFirst();
    }

    /** A line that passed every check that does not need the stock. */
    private record Paso(LineaMovimiento linea, Item item, Map<Long, BigDecimal> necesarios /* supply -> amount, checkbox only */) { }

    /**
     * Shared by every manual command: one line is a batch of one, without "Línea N:" in its errors.
     * Any exception rolls the whole transaction back, so a failing line leaves nothing saved.
     */
    private List<SaldoItem> aplicar(TipoItem tipo, List<LineaMovimiento> lineas, Long usuarioId, boolean numeradas) {
        // 1. Everything that does not need the stock, before taking any lock.
        Map<Long, CostoInsumo> datosItems = tipo == TipoItem.INSUMO
                ? insumos.costosDe(lineas.stream().map(LineaMovimiento::itemId).collect(Collectors.toSet()))
                : Map.of();
        List<Paso> pasos = new ArrayList<>();
        Map<Long, Integer> lineaDe = new HashMap<>();
        for (int i = 0; i < lineas.size(); i++) {
            LineaMovimiento linea = lineas.get(i);
            Integer repetida = lineaDe.putIfAbsent(linea.itemId(), i);
            pasos.add(enLinea(i, numeradas, () -> {
                if (repetida != null) {
                    throw new DatoInvalidoException("El ítem ya está en la línea %d".formatted(repetida + 1));
                }
                Item item = tipo == TipoItem.PRODUCTO ? Item.de(producto(linea.itemId())) : insumo(datosItems, linea.itemId());
                return validar(linea, item, numeradas);
            }));
        }

        // 2. Lock in the global order: PRODUCTO before INSUMO, ids ascending (bloquear sorts them).
        Set<Long> idsItems = pasos.stream().map(p -> p.item().id()).collect(Collectors.toSet());
        Set<Long> idsRecetas = pasos.stream().flatMap(p -> p.necesarios().keySet().stream()).collect(Collectors.toSet());
        Map<Long, Saldo> saldosItems = bloquear(tipo, idsItems);
        // Only empanada lines spend supplies, so a supply batch never has recipe ids to lock.
        Map<Long, Saldo> saldosInsumos = tipo == TipoItem.PRODUCTO ? bloquear(TipoItem.INSUMO, idsRecetas) : Map.of();
        Map<Long, CostoInsumo> datosRecetas = idsRecetas.isEmpty() ? Map.of() : insumos.costosDe(idsRecetas);

        // 3. Apply, in order, on the same locked balances.
        List<SaldoItem> resultado = new ArrayList<>();
        for (int i = 0; i < pasos.size(); i++) {
            Paso paso = pasos.get(i);
            resultado.add(enLinea(i, numeradas, () -> aplicar(paso, saldosItems.get(paso.item().id()), saldosInsumos,
                    datosRecetas, usuarioId, numeradas)));
        }
        return resultado;
    }

    private Paso validar(LineaMovimiento linea, Item item, boolean numerada) {
        Operacion operacion = linea.operacion();
        if (operacion == Operacion.AJUSTE) {
            if (linea.visto() == null) {
                throw new DatoInvalidoException("Falta el stock que estabas viendo");
            }
            if (linea.cantidad().signum() < 0) {
                throw new DatoInvalidoException("El stock contado no puede ser negativo");
            }
            if (linea.motivo() != null && !linea.motivo().isBlank()) {
                throw new DatoInvalidoException("El motivo solo se carga en ingresos y egresos");
            }
        } else if (linea.cantidad().signum() <= 0) {
            throw new DatoInvalidoException("La cantidad debe ser mayor a cero");
        }
        if (linea.usarInsumos() && operacion != Operacion.INGRESO) {
            throw new DatoInvalidoException("\"Usar insumos actuales\" solo aplica a ingresos");
        }
        item.exigirCantidadValida(linea.cantidad());
        if (operacion == Operacion.INGRESO && !item.puedeSumar()) {
            throw new ConflictoException(sinReceta(item, numerada));
        }
        Map<Long, BigDecimal> necesarios = linea.usarInsumos() ? necesariosPara(item.producto(), linea.cantidad()) : Map.of();
        return new Paso(linea, item, necesarios);
    }

    private SaldoItem aplicar(Paso paso, Saldo saldo, Map<Long, Saldo> saldosInsumos, Map<Long, CostoInsumo> datosRecetas,
                              Long usuarioId, boolean numerada) {
        LineaMovimiento linea = paso.linea();
        Item item = paso.item();
        BigDecimal cantidad = linea.cantidad();
        switch (linea.operacion()) {
            case INGRESO -> {
                if (linea.usarInsumos()) {
                    producir(paso, saldo, saldosInsumos, datosRecetas, usuarioId);
                } else {
                    saldo.ingresar(cantidad);
                    guardar(movimiento(saldo, TipoMovimiento.INGRESO, OrigenMovimiento.INGRESO_MANUAL, cantidad, usuarioId)
                            .motivo(linea.motivo()));
                }
            }
            case EGRESO -> {
                if (!saldo.alcanza(cantidad)) {
                    throw new ConflictoException("No hay stock suficiente de '%s': hay %s y se quieren egresar %s"
                            .formatted(item.nombre(), item.formato(saldo.getCantidad()), item.formato(cantidad)));
                }
                saldo.egresar(cantidad);
                guardar(movimiento(saldo, TipoMovimiento.EGRESO, OrigenMovimiento.EGRESO_MANUAL, cantidad.negate(), usuarioId)
                        .motivo(linea.motivo()));
            }
            case AJUSTE -> {
                if (saldo.getCantidad().compareTo(linea.visto()) != 0) {
                    throw new ConflictoException(
                            "El stock de '%s' cambió mientras lo editabas: ahora hay %s. Revisá el número y volvé a intentar."
                                    .formatted(item.nombre(), item.formato(saldo.getCantidad())));
                }
                int sentido = cantidad.compareTo(saldo.getCantidad());
                if (sentido > 0 && !item.puedeSumar()) {
                    throw new ConflictoException(sinReceta(item, numerada));
                }
                if (sentido != 0) { // the same value: nothing changed, no movement
                    BigDecimal delta = saldo.ajustar(cantidad);
                    TipoMovimiento tipo = sentido > 0 ? TipoMovimiento.INGRESO : TipoMovimiento.EGRESO;
                    guardar(movimiento(saldo, tipo, OrigenMovimiento.AJUSTE, delta, usuarioId));
                }
            }
        }
        return saldoDe(saldo);
    }

    /**
     * Empanadas in with "Usar insumos actuales": checks every supply against what is left now
     * (earlier lines included) and names all the short ones at once.
     */
    private void producir(Paso paso, Saldo saldoProducto, Map<Long, Saldo> saldosInsumos,
                          Map<Long, CostoInsumo> datos, Long usuarioId) {
        BigDecimal cantidad = paso.linea().cantidad();
        String lote = "%s × %s".formatted(cantidad.stripTrailingZeros().toPlainString(), paso.item().nombre());

        List<String> faltantes = new ArrayList<>();
        paso.necesarios().forEach((insumoId, necesario) -> {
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
                cantidad, usuarioId).motivo(paso.linea().motivo()));
        paso.necesarios().forEach((insumoId, necesario) -> {
            Saldo saldo = saldosInsumos.get(insumoId);
            saldo.egresar(necesario);
            guardar(movimiento(saldo, TipoMovimiento.EGRESO, OrigenMovimiento.CONSUMO_PRODUCCION, necesario.negate(), usuarioId)
                    .loteId(ingreso.getId()).motivo(lote));
        });
    }

    /** Batch errors say which line failed; a single command's errors stay as they always were. */
    private static <T> T enLinea(int indice, boolean numerada, Supplier<T> paso) {
        if (!numerada) {
            return paso.get();
        }
        String linea = "Línea %d: ".formatted(indice + 1);
        try {
            return paso.get();
        } catch (ConflictoException e) {
            throw new ConflictoException(linea + e.getMessage(), e);
        } catch (DatoInvalidoException e) {
            throw new DatoInvalidoException(linea + e.getMessage(), e);
        } catch (NoEncontradoException e) {
            throw new NoEncontradoException(linea + e.getMessage(), e);
        }
    }

    /** In a batch the line number alone does not say which product: the name is added. */
    private static String sinReceta(Item item, boolean numerada) {
        return numerada ? "%s ('%s')".formatted(SIN_RECETA, item.nombre()) : SIN_RECETA;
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
     * One page of the ledger, filtered and sorted in the database. Three queries whatever the page size (page, count and
     * one batch per name source), no entity loaded.
     */
    @Transactional(readOnly = true)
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
                    nombresUsuarios.getOrDefault(f.registradoPor(), desconocido(f.registradoPor())));
        }));
    }

    // ---------- helpers ----------

    /** What a command needs to know about the item: its name for messages, its unit, its rules. */
    /**
     * What a command needs to know about the item: its name for messages, its unit, its rules.
     *
     * @param producto the empanada and its recipe; null for a supply
     */
    private record Item(TipoItem tipo, Long id, String nombre, String unidad, ProductoConReceta producto) {

        static Item de(ProductoConReceta producto) {
            return new Item(TipoItem.PRODUCTO, producto.id(), producto.nombre(), UNIDADES, producto);
        }

        /** Only a product without recipe cannot go up. */
        boolean puedeSumar() {
            return producto == null || producto.tieneReceta();
        }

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

    private static Item insumo(Map<Long, CostoInsumo> datos, Long insumoId) {
        CostoInsumo insumo = datos.get(insumoId);
        if (insumo == null) {
            throw new NoEncontradoException("No existe el insumo %d".formatted(insumoId));
        }
        return new Item(TipoItem.INSUMO, insumoId, insumo.nombre(), unidad(insumo.unidadBase()), null);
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
