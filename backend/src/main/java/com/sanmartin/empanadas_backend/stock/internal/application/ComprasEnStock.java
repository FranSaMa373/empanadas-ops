package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CompraAnulada;
import com.sanmartin.empanadas_backend.abastecimiento.CompraCorregida;
import com.sanmartin.empanadas_backend.abastecimiento.CompraRegistrada;
import com.sanmartin.empanadas_backend.stock.internal.domain.ContextoMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Referencia;
import com.sanmartin.empanadas_backend.stock.internal.domain.Stock;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.MovimientoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Purchases move stock. A plain synchronous {@code @EventListener} on purpose (not
 * {@code @TransactionalEventListener} nor {@code @ApplicationModuleListener}): it runs inside the
 * purchase's transaction, so the purchase and its movements are saved together or not at all.
 * The trigger to go asynchronous is written in docs/architecture.md §6.3.3.
 */
@Component
@RequiredArgsConstructor
class ComprasEnStock {

    private final BloqueoDeStock bloqueo;
    private final MovimientoRepository movimientos;
    private final Clock clock;

    /** One INGRESO per line. */
    @EventListener
    @Transactional
    public void on(CompraRegistrada compra) {
        ContextoMovimiento contexto = contexto(OrigenMovimiento.COMPRA, compra.compraId(), compra.codigo(), compra.usuarioId());
        Map<Long, BigDecimal> lineas = porInsumo(compra.lineas());
        Map<Long, Stock> stocks = bloqueo.bloquearInsumos(lineas.keySet());
        lineas.forEach((insumoId, cantidad) -> movimientos.save(stocks.get(insumoId).ingresar(cantidad, contexto)));
    }

    /** Inverse movements, stopping at zero: the stock may already have been used. */
    @EventListener
    @Transactional
    public void on(CompraAnulada compra) {
        ContextoMovimiento contexto = contexto(OrigenMovimiento.ANULACION_COMPRA, compra.compraId(), compra.codigo(),
                compra.usuarioId());
        Map<Long, BigDecimal> lineas = porInsumo(compra.lineas());
        Map<Long, Stock> stocks = bloqueo.bloquearInsumos(lineas.keySet());
        lineas.forEach((insumoId, cantidad) -> movimientos.save(stocks.get(insumoId).egresarHastaCero(cantidad, contexto)));
    }

    /**
     * ONE net movement per supply (new − old), never "undo then redo": with a floor at zero,
     * undoing first would lose what was already used (1 −5→0 +7 = 7 instead of 3).
     */
    @EventListener
    @Transactional
    public void on(CompraCorregida compra) {
        ContextoMovimiento contexto = contexto(OrigenMovimiento.CORRECCION_COMPRA, compra.compraId(), compra.codigo(),
                compra.usuarioId());
        Map<Long, BigDecimal> anteriores = porInsumo(compra.anteriores());
        Map<Long, BigDecimal> nuevas = porInsumo(compra.nuevas());
        Set<Long> ids = new TreeSet<>(anteriores.keySet());
        ids.addAll(nuevas.keySet());
        Map<Long, Stock> stocks = bloqueo.bloquearInsumos(ids);
        for (Long insumoId : ids) {
            BigDecimal delta = nuevas.getOrDefault(insumoId, BigDecimal.ZERO)
                    .subtract(anteriores.getOrDefault(insumoId, BigDecimal.ZERO));
            Stock stock = stocks.get(insumoId);
            if (delta.signum() > 0) {
                movimientos.save(stock.ingresar(delta, contexto));
            } else if (delta.signum() < 0) {
                movimientos.save(stock.egresarHastaCero(delta.negate(), contexto));
            }
        }
    }

    private ContextoMovimiento contexto(OrigenMovimiento origen, Long compraId, String codigo, Long usuarioId) {
        return new ContextoMovimiento(origen, new Referencia.DeCompra(compraId, codigo), null, usuarioId, clock.instant());
    }

    /**
     * Supply id → quantity, in line order (the ledger keeps the purchase's order). A supply appears at most once per purchase (Compra rejects a
     * repeat); summed anyway so a repeat could never be lost nor break the one-movement-per-supply
     * index of V12.
     */
    private static Map<Long, BigDecimal> porInsumo(List<CantidadInsumo> lineas) {
        return lineas.stream().collect(Collectors.toMap(CantidadInsumo::insumoId, CantidadInsumo::cantidad,
                BigDecimal::add, LinkedHashMap::new));
    }
}
