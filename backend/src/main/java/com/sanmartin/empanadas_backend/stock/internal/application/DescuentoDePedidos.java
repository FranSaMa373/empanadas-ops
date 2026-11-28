package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostosInsumos;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.stock.CantidadProductoPedido;
import com.sanmartin.empanadas_backend.stock.InsumoFaltantePedido;
import com.sanmartin.empanadas_backend.stock.ResultadoPedidoStock;
import com.sanmartin.empanadas_backend.stock.StockDePedidos;
import com.sanmartin.empanadas_backend.stock.StockProductoPedido;
import com.sanmartin.empanadas_backend.stock.internal.application.BloqueoDeStock.Bloqueados;
import com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.ContextoMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Movimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Referencia;
import com.sanmartin.empanadas_backend.stock.internal.domain.Stock;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.MovimientoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * {@link StockDePedidos}: an order's empanadas out, going over the stock by producing the shortfall
 * on the spot (S3) and topping up any short supply at its last price, and back in on cancellation (D2).
 *
 * <p>Idempotency: every movement of an order carries its id (column pedido_id). The check runs
 * after the stock locks are taken, so a second call for the same order (a retry, or the same call
 * at the same time) waits for the first one to end and then sees its movements; the unique index
 * of V17 is the last guard.
 */
@Service
@RequiredArgsConstructor
class DescuentoDePedidos implements StockDePedidos {

    private static final List<OrigenMovimiento> DEL_DESCUENTO =
            List.of(OrigenMovimiento.PRODUCCION_PEDIDO, OrigenMovimiento.PEDIDO);

    private final BloqueoDeStock bloqueo;
    private final Produccion produccion;
    private final MovimientoRepository movimientos;
    private final ConsultasStock consultas;
    private final CostosInsumos insumos;
    private final RecetasProductos productos;
    private final Clock clock;

    @Override
    @Transactional
    public ResultadoPedidoStock descontarPedido(Long pedidoId, int numeroDelDia, List<CantidadProductoPedido> lineas,
                                                Long usuarioId) {
        Objects.requireNonNull(pedidoId);
        Objects.requireNonNull(usuarioId);
        // 1. Everything that does not need the stock, before taking any lock.
        SortedMap<Long, BigDecimal> cantidades = cantidadesPorProducto(lineas);
        Map<Long, ItemDeLinea> items = new TreeMap<>();
        cantidades.keySet().forEach(id -> items.put(id, ItemDeLinea.de(productos.productoDe(id)
                .orElseThrow(() -> new NoEncontradoException("No existe el producto %d".formatted(id))))));
        // Every supply any recipe could spend: which products fall short is only known under the lock.
        Set<Long> idsInsumos = items.values().stream()
                .filter(item -> item.producto().tieneReceta())
                .flatMap(item -> item.producto().ingredientes().stream().map(CantidadInsumo::insumoId))
                .collect(Collectors.toSet());

        // 2. Lock in the global order (products, then supplies); then a repeat sees the first call.
        Bloqueados bloqueados = bloqueo.bloquear(cantidades.keySet(), idsInsumos);
        if (movimientos.existsByPedidoIdAndOrigen(pedidoId, OrigenMovimiento.PEDIDO)) {
            return yaDescontado(pedidoId);
        }
        Map<Long, CostoInsumo> datosInsumos = idsInsumos.isEmpty() ? Map.of() : insumos.costosDe(idsInsumos);

        // 3. Per product, ascending id: produce the shortfall if any, then take the order's quantity.
        Instant ahora = clock.instant();
        String motivo = MensajesStock.pedido(numeroDelDia);
        ContextoMovimiento produccionPedido = contexto(OrigenMovimiento.PRODUCCION_PEDIDO, pedidoId, motivo, usuarioId, ahora);
        ContextoMovimiento salida = contexto(OrigenMovimiento.PEDIDO, pedidoId, motivo, usuarioId, ahora);
        List<StockProductoPedido> resultado = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        cantidades.forEach((productoId, cantidad) -> {
            ItemDeLinea item = items.get(productoId);
            Stock stock = bloqueados.productos().get(productoId);
            BigDecimal faltante = cantidad.subtract(stock.getCantidad());
            BigDecimal producidas = BigDecimal.ZERO;
            boolean sinReceta = false;
            List<InsumoFaltantePedido> insumosFaltantes = List.of();
            if (faltante.signum() > 0) {
                producidas = faltante;
                if (item.producto().tieneReceta()) {
                    insumosFaltantes = produccion.producirSinBloquear(item, faltante,
                            Produccion.necesariosPara(item.producto(), faltante), stock, bloqueados.insumos(),
                            datosInsumos, produccionPedido);
                    List<InsumoFaltantePedido> sinPrecio = insumosFaltantes.stream()
                            .filter(f -> f.costoUnitario() == null).toList();
                    if (!sinPrecio.isEmpty()) {
                        avisos.add(MensajesStock.avisoInsumosSinPrecio(item.nombre(), faltante, sinPrecio));
                    }
                } else {
                    sinReceta = true;
                    movimientos.save(stock.ingresar(faltante, produccionPedido));
                    avisos.add(MensajesStock.avisoSinReceta(item.nombre(), faltante));
                }
            }
            movimientos.save(stock.egresar(cantidad, salida));
            resultado.add(new StockProductoPedido(productoId, item.nombre(), cantidad, producidas, sinReceta,
                    insumosFaltantes));
        });
        return new ResultadoPedidoStock(false, resultado, avisos);
    }

    @Override
    @Transactional
    public void devolverPedido(Long pedidoId, int numeroDelDia, Long usuarioId) {
        Objects.requireNonNull(pedidoId);
        Objects.requireNonNull(usuarioId);
        SortedMap<Long, BigDecimal> tomadas = new TreeMap<>();
        movimientos.deUnPedido(pedidoId, List.of(OrigenMovimiento.PEDIDO))
                .forEach(m -> tomadas.merge(m.getItem().getItemId(), m.getCantidad().negate(), BigDecimal::add));
        if (tomadas.isEmpty()) {
            return; // it never took stock (an order taken before stock moved at creation, never printed)
        }
        Map<Long, Stock> stocks = bloqueo.bloquear(tomadas.keySet(), Set.of()).productos();
        if (movimientos.existsByPedidoIdAndOrigen(pedidoId, OrigenMovimiento.CANCELACION_PEDIDO)) {
            return;
        }
        // Only what the order took comes back; the automatic production stays (D2).
        ContextoMovimiento contexto = contexto(OrigenMovimiento.CANCELACION_PEDIDO, pedidoId,
                MensajesStock.pedidoCancelado(numeroDelDia), usuarioId, clock.instant());
        tomadas.forEach((productoId, cantidad) -> movimientos.save(stocks.get(productoId).ingresar(cantidad, contexto)));
    }

    @Override
    public Map<Long, BigDecimal> saldosDeProductos(Set<Long> productoIds) {
        Objects.requireNonNull(productoIds);
        // A missing row already reads as 0 in ConsultasStock: one entry per requested id.
        return consultas.saldos(TipoItem.PRODUCTO, productoIds).stream()
                .collect(Collectors.toMap(SaldoItem::itemId, SaldoItem::cantidad, (a, b) -> a, TreeMap::new));
    }

    /** Product id ascending → quantity, a repeated product summed. */
    private static SortedMap<Long, BigDecimal> cantidadesPorProducto(List<CantidadProductoPedido> lineas) {
        if (lineas == null || lineas.isEmpty()) {
            throw new DatoInvalidoException("El pedido no tiene empanadas");
        }
        SortedMap<Long, BigDecimal> cantidades = new TreeMap<>();
        for (CantidadProductoPedido linea : lineas) {
            if (linea == null || linea.productoId() == null) {
                throw new DatoInvalidoException("Falta el producto");
            }
            if (linea.cantidad() <= 0) {
                throw new DatoInvalidoException("La cantidad debe ser mayor a cero");
            }
            cantidades.merge(linea.productoId(), BigDecimal.valueOf(linea.cantidad()), BigDecimal::add);
        }
        return cantidades;
    }

    /** What the order recorded when it took its stock; the warnings are not repeated. */
    private ResultadoPedidoStock yaDescontado(Long pedidoId) {
        SortedMap<Long, BigDecimal> egresadas = new TreeMap<>();
        SortedMap<Long, BigDecimal> producidas = new TreeMap<>();
        for (Movimiento m : movimientos.deUnPedido(pedidoId, DEL_DESCUENTO)) {
            Long productoId = m.getItem().getItemId();
            if (m.getOrigen() == OrigenMovimiento.PEDIDO) {
                egresadas.merge(productoId, m.getCantidad().negate(), BigDecimal::add);
            } else {
                producidas.merge(productoId, m.getCantidad(), BigDecimal::add);
            }
        }
        Map<Long, String> nombres = productos.nombresDe(egresadas.keySet());
        List<StockProductoPedido> resultado = egresadas.entrySet().stream()
                .map(e -> new StockProductoPedido(e.getKey(), nombres.getOrDefault(e.getKey(), "#" + e.getKey()),
                        e.getValue(), producidas.getOrDefault(e.getKey(), BigDecimal.ZERO), false, List.of()))
                .toList();
        return new ResultadoPedidoStock(true, resultado, List.of());
    }

    private static ContextoMovimiento contexto(OrigenMovimiento origen, Long pedidoId, String motivo, Long usuarioId,
                                               Instant ahora) {
        return new ContextoMovimiento(origen, new Referencia.DePedido(pedidoId), motivo, usuarioId, ahora);
    }
}
