package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.productos.ProductoConReceta;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.stock.InsumoFaltantePedido;
import com.sanmartin.empanadas_backend.stock.internal.domain.ContextoMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Movimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.Referencia;
import com.sanmartin.empanadas_backend.stock.internal.domain.Stock;
import com.sanmartin.empanadas_backend.stock.internal.domain.StockInsuficiente;
import com.sanmartin.empanadas_backend.stock.internal.infrastructure.persistence.MovimientoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Empanadas in with "Usar insumos actuales" (S6): one change that spans several stocks, the
 * empanada's and each supply of its recipe. It does not lock: the caller already holds every stock
 * involved, taken in the global order (see {@link BloqueoDeStock}), because a batch of lines must
 * lock all of them before applying any.
 */
@Component
@RequiredArgsConstructor
class Produccion {

    private final MovimientoRepository movimientos;

    /**
     * Supply id (ascending, the lock order) → quantity N empanadas take: cantidad_receta × N / rinde,
     * rounded once to the columns' scale.
     */
    static SortedMap<Long, BigDecimal> necesariosPara(ProductoConReceta producto, BigDecimal cantidad) {
        SortedMap<Long, BigDecimal> necesarios = new TreeMap<>();
        BigDecimal rinde = BigDecimal.valueOf(producto.rinde());
        for (CantidadInsumo ingrediente : producto.ingredientes()) {
            BigDecimal necesario = ingrediente.cantidad().multiply(cantidad).divide(rinde, Stock.ESCALA, RoundingMode.HALF_UP);
            if (necesario.signum() > 0) { // a tiny share can round to 0: nothing to spend, no movement
                necesarios.put(ingrediente.insumoId(), necesario);
            }
        }
        return necesarios;
    }

    /**
     * Enters the empanadas and spends each supply from what is left now (earlier lines included).
     * When any supply is short, ONE 409 names all of them; the caller's transaction then rolls
     * back what was already applied, so nothing is saved.
     *
     * @param necesarios      from {@link #necesariosPara}
     * @param stocksInsumos   locked, at least the keys of {@code necesarios}
     * @param datosInsumos    names and units of those supplies, for the message
     * @param contexto        the empanadas' context (origin PRODUCCION, the user's motivo)
     */
    void producir(ItemDeLinea producto, BigDecimal cantidad, Map<Long, BigDecimal> necesarios, Stock stockProducto,
                  Map<Long, Stock> stocksInsumos, Map<Long, CostoInsumo> datosInsumos, ContextoMovimiento contexto) {
        Movimiento ingreso = movimientos.save(stockProducto.ingresar(cantidad, contexto));

        String lote = MensajesStock.lote(cantidad, producto.nombre());
        ContextoMovimiento consumo = consumoDe(ingreso, lote, contexto);
        List<Movimiento> consumos = new ArrayList<>();
        List<String> faltantes = new ArrayList<>();
        necesarios.forEach((insumoId, necesario) -> {
            try {
                consumos.add(stocksInsumos.get(insumoId).egresar(necesario, consumo));
            } catch (StockInsuficiente e) {
                faltantes.add(MensajesStock.insumoFaltante(insumoDeReceta(datosInsumos, insumoId), e));
            }
        });
        if (!faltantes.isEmpty()) {
            throw new ConflictoException(MensajesStock.insumosInsuficientes(lote, faltantes));
        }
        movimientos.saveAll(consumos);
    }

    /**
     * The same production for an order's shortfall (S3), but it never blocks: a supply that does
     * not cover its share goes down only to 0, its movement keeping what was needed
     * ({@code solicitada}), and is returned so the order can warn about it.
     *
     * @param contexto the empanadas' context (origin PRODUCCION_PEDIDO, pointing to the order)
     * @return the supplies that stopped at 0, ascending supply id; empty when all of them covered it
     */
    List<InsumoFaltantePedido> producirSinBloquear(ItemDeLinea producto, BigDecimal cantidad,
                                                   Map<Long, BigDecimal> necesarios, Stock stockProducto,
                                                   Map<Long, Stock> stocksInsumos, Map<Long, CostoInsumo> datosInsumos,
                                                   ContextoMovimiento contexto) {
        Movimiento ingreso = movimientos.save(stockProducto.ingresar(cantidad, contexto));
        ContextoMovimiento consumo = consumoDe(ingreso, MensajesStock.lote(cantidad, producto.nombre()), contexto);
        List<InsumoFaltantePedido> faltantes = new ArrayList<>();
        necesarios.forEach((insumoId, necesario) -> {
            Movimiento gasto = movimientos.save(stocksInsumos.get(insumoId).egresarHastaCero(necesario, consumo));
            if (gasto.getSolicitada() != null) {
                CostoInsumo insumo = insumoDeReceta(datosInsumos, insumoId);
                faltantes.add(new InsumoFaltantePedido(insumoId, insumo.nombre(), MensajesStock.unidad(insumo.unidadBase()),
                        necesario, gasto.getCantidad().negate()));
            }
        });
        return faltantes;
    }

    /** The supplies a batch spends point to the batch's ingress and say "N × name". */
    private static ContextoMovimiento consumoDe(Movimiento ingreso, String lote, ContextoMovimiento contexto) {
        return new ContextoMovimiento(OrigenMovimiento.CONSUMO_PRODUCCION, new Referencia.DeLote(ingreso.getId()), lote,
                contexto.usuarioId(), contexto.instante());
    }

    private static CostoInsumo insumoDeReceta(Map<Long, CostoInsumo> datos, Long insumoId) {
        CostoInsumo insumo = datos.get(insumoId);
        if (insumo == null) {
            // Supplies are never hard-deleted and recipes only accept existing ones.
            throw new IllegalStateException("La receta usa el insumo %d, que no existe".formatted(insumoId));
        }
        return insumo;
    }
}
