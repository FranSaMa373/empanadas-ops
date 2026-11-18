package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostosInsumos;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.stock.internal.application.BloqueoDeStock.Bloqueados;
import com.sanmartin.empanadas_backend.stock.internal.application.command.LineaMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.command.Operacion;
import com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.ContextoMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Referencia;
import com.sanmartin.empanadas_backend.stock.internal.domain.Stock;
import com.sanmartin.empanadas_backend.stock.internal.domain.StockInsuficiente;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.MovimientoRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The manual stock commands, the same for supplies and empanadas. Every command is a list of lines
 * applied in one transaction, all or nothing; a single command is a list of one. A failing line
 * throws {@link ErrorEnLinea}: the web layer decides whether the user sees its number.
 */
@Service
@Validated
@RequiredArgsConstructor
public class ComandosStock {

    /** Most lines one "Nuevo movimiento" may carry: a bigger one is a load risk, not a feature. */
    public static final int MAXIMO_LINEAS = 100;

    private final BloqueoDeStock bloqueo;
    private final Produccion produccion;
    private final MovimientoRepository movimientos;
    private final CostosInsumos insumos;
    private final RecetasProductos productos;
    private final Clock clock;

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
     * transaction (see {@link Produccion}); if any of them is short nothing is saved and the user
     * can uncheck the box to load the empanadas anyway.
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
     * The "Nuevo movimiento" dialog: several items of one type, all or nothing. Every stock
     * involved (the lines' items and the supplies their recipes spend) is locked first; then the
     * lines apply in order, so a later line sees what the earlier ones left.
     *
     * @return the resulting balance of each line's item, in line order
     */
    @Transactional
    public List<SaldoItem> registrar(@NotNull TipoItem tipo,
                                     @NotNull
                                     @Size(min = 1, max = MAXIMO_LINEAS, message = "Cargá entre 1 y " + MAXIMO_LINEAS + " líneas")
                                     List<@NotNull @Valid LineaMovimiento> lineas,
                                     @NotNull Long usuarioId) {
        return aplicar(tipo, lineas, usuarioId);
    }

    private SaldoItem uno(TipoItem tipo, LineaMovimiento linea, Long usuarioId) {
        return aplicar(tipo, List.of(linea), usuarioId).getFirst();
    }

    /** A line that passed every check that does not need the stock. */
    private record Paso(LineaMovimiento linea, ItemDeLinea item, Map<Long, BigDecimal> necesarios /* checkbox only */) { }

    /** Any exception rolls the whole transaction back, so a failing line leaves nothing saved. */
    private List<SaldoItem> aplicar(TipoItem tipo, List<LineaMovimiento> lineas, Long usuarioId) {
        // 1. Everything that does not need the stock, before taking any lock.
        Map<Long, CostoInsumo> datosItems = tipo == TipoItem.INSUMO
                ? insumos.costosDe(lineas.stream().map(LineaMovimiento::itemId).collect(Collectors.toSet()))
                : Map.of();
        List<Paso> pasos = new ArrayList<>();
        Map<Long, Integer> lineaDe = new HashMap<>();
        for (int i = 0; i < lineas.size(); i++) {
            LineaMovimiento linea = lineas.get(i);
            Integer repetida = lineaDe.putIfAbsent(linea.itemId(), i);
            pasos.add(enLinea(i, () -> {
                if (repetida != null) {
                    throw new DatoInvalidoException("El ítem ya está en la línea %d".formatted(repetida + 1));
                }
                return validar(linea, tipo == TipoItem.PRODUCTO ? producto(linea.itemId()) : insumo(datosItems, linea.itemId()));
            }));
        }

        // 2. Lock everything at once, in the global order (BloqueoDeStock owns it).
        Set<Long> idsItems = pasos.stream().map(p -> p.item().id()).collect(Collectors.toSet());
        // Only empanada lines spend supplies, so a supply batch never has recipe ids to lock.
        Set<Long> idsRecetas = pasos.stream().flatMap(p -> p.necesarios().keySet().stream()).collect(Collectors.toSet());
        Bloqueados bloqueados = tipo == TipoItem.PRODUCTO
                ? bloqueo.bloquear(idsItems, idsRecetas)
                : bloqueo.bloquear(Set.of(), idsItems);
        Map<Long, CostoInsumo> datosRecetas = idsRecetas.isEmpty() ? Map.of() : insumos.costosDe(idsRecetas);

        // 3. Apply, in order, on the same locked stocks.
        List<SaldoItem> resultado = new ArrayList<>();
        for (int i = 0; i < pasos.size(); i++) {
            Paso paso = pasos.get(i);
            resultado.add(enLinea(i, () -> aplicar(paso, bloqueados, datosRecetas, usuarioId)));
        }
        return resultado;
    }

    private Paso validar(LineaMovimiento linea, ItemDeLinea item) {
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
            throw new ProductoSinReceta(item.nombre());
        }
        Map<Long, BigDecimal> necesarios = linea.usarInsumos()
                ? Produccion.necesariosPara(item.producto(), linea.cantidad())
                : Map.of();
        return new Paso(linea, item, necesarios);
    }

    private SaldoItem aplicar(Paso paso, Bloqueados bloqueados, Map<Long, CostoInsumo> datosRecetas, Long usuarioId) {
        LineaMovimiento linea = paso.linea();
        ItemDeLinea item = paso.item();
        Stock stock = bloqueados.de(item.tipo(), item.id());
        BigDecimal cantidad = linea.cantidad();
        switch (linea.operacion()) {
            case INGRESO -> {
                if (linea.usarInsumos()) {
                    produccion.producir(item, cantidad, paso.necesarios(), stock, bloqueados.insumos(), datosRecetas,
                            contexto(OrigenMovimiento.PRODUCCION, linea.motivo(), usuarioId));
                } else {
                    movimientos.save(stock.ingresar(cantidad, contexto(OrigenMovimiento.INGRESO_MANUAL, linea.motivo(), usuarioId)));
                }
            }
            case EGRESO -> {
                try {
                    movimientos.save(stock.egresar(cantidad, contexto(OrigenMovimiento.EGRESO_MANUAL, linea.motivo(), usuarioId)));
                } catch (StockInsuficiente e) {
                    throw new ConflictoException(MensajesStock.stockInsuficiente(item, e), e);
                }
            }
            case AJUSTE -> {
                if (stock.getCantidad().compareTo(linea.visto()) != 0) {
                    throw new ConflictoException(MensajesStock.stockCambiado(item, stock.getCantidad()));
                }
                if (cantidad.compareTo(stock.getCantidad()) > 0 && !item.puedeSumar()) {
                    throw new ProductoSinReceta(item.nombre());
                }
                // The same value: nothing changed, no movement.
                stock.ajustar(cantidad, contexto(OrigenMovimiento.AJUSTE, null, usuarioId)).ifPresent(movimientos::save);
            }
        }
        return new SaldoItem(item.id(), stock.getCantidad());
    }

    /** The user's 400/404/409 of a line travel with its index; anything else is a bug and stays a 500. */
    private static <T> T enLinea(int indice, Supplier<T> paso) {
        try {
            return paso.get();
        } catch (ConflictoException | DatoInvalidoException | NoEncontradoException e) {
            throw new ErrorEnLinea(indice, e);
        }
    }

    private ContextoMovimiento contexto(OrigenMovimiento origen, String motivo, Long usuarioId) {
        return new ContextoMovimiento(origen, Referencia.NINGUNA, motivo, usuarioId, clock.instant());
    }

    private static ItemDeLinea insumo(Map<Long, CostoInsumo> datos, Long insumoId) {
        CostoInsumo insumo = datos.get(insumoId);
        if (insumo == null) {
            throw new NoEncontradoException("No existe el insumo %d".formatted(insumoId));
        }
        return ItemDeLinea.de(insumoId, insumo);
    }

    private ItemDeLinea producto(Long productoId) {
        return ItemDeLinea.de(productos.productoDe(productoId)
                .orElseThrow(() -> new NoEncontradoException("No existe el producto %d".formatted(productoId))));
    }
}
