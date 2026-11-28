package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.pedidos.internal.application.query.ComandaImpresion;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaDeNegocio;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.PedidoRepository;
import com.sanmartin.empanadas_backend.productos.ProductoDeComanda;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.stock.CantidadProductoPedido;
import com.sanmartin.empanadas_backend.stock.ResultadoPedidoStock;
import com.sanmartin.empanadas_backend.stock.StockDePedidos;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Clock;
import java.util.List;

/**
 * The print queue (S6): the orders waiting for their comanda, one comanda to reprint, and "marcar
 * impreso", which moves the order to EN_PREPARACION and takes its empanadas out of stock (S3) with
 * the order row locked, as the stock port asks.
 */
@Service
@Validated
@RequiredArgsConstructor
public class ColaImpresionService {

    private final PedidoRepository pedidos;
    private final RecetasProductos productos;
    private final StockDePedidos stock;
    private final Clock clock;

    /**
     * Today's orders in TOMADO, oldest first, with the full grid. The counter app prints them and
     * calls {@link #marcarImpreso}. Orders of earlier days are left out: they are never printed by
     * surprise the next night.
     */
    @Transactional(readOnly = true)
    public List<ComandaImpresion> colaImpresion() {
        List<ProductoDeComanda> comanda = productos.productosDeComanda();
        return pedidos.findDelDiaEnEstado(DiaDeNegocio.fecha(clock.instant()), EstadoPedido.TOMADO).stream()
                .map(p -> new ComandaImpresion(PedidosVistas.vista(p), PedidosVistas.grilla(p, comanda)))
                .toList();
    }

    /** To reprint from the Comandas screen. */
    @Transactional(readOnly = true)
    public ComandaImpresion comanda(@NotNull Long id) {
        Pedido p = pedidos.findById(id).orElseThrow(() -> PedidosService.noExiste(id));
        return new ComandaImpresion(PedidosVistas.vista(p), PedidosVistas.grilla(p, productos.productosDeComanda()));
    }

    /**
     * The comanda came out (S6): TOMADO → EN_PREPARACION and its empanadas leave stock, producing the
     * shortfall without ever blocking (S3); the warnings are stored and returned. Printing again
     * changes nothing and answers the same warnings. 409 when cancelled.
     */
    @Transactional
    public PedidoVista marcarImpreso(@NotNull Long id, @NotNull Long usuarioId) {
        Pedido p = pedidos.lockById(id).orElseThrow(() -> PedidosService.noExiste(id));
        if (p.marcarImpreso(clock.instant())) {
            ResultadoPedidoStock r = stock.descontarPedido(p.getId(), p.getNumeroDelDia(), cantidadesStock(p), usuarioId);
            p.registrarAvisosStock(r.avisos());
        }
        return PedidosVistas.vista(pedidos.saveAndFlush(p));
    }

    private static List<CantidadProductoPedido> cantidadesStock(Pedido p) {
        return p.getLineas().stream().map(l -> new CantidadProductoPedido(l.getProductoId(), l.cantidad())).toList();
    }
}
