package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.pedidos.PedidoCambiado;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.ComandaImpresion;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaDeNegocio;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.PedidoRepository;
import com.sanmartin.empanadas_backend.productos.ProductoDeComanda;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.stock.ResultadoPedidoStock;
import com.sanmartin.empanadas_backend.stock.StockDePedidos;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Clock;
import java.util.List;

/**
 * The print queue (S6): the orders waiting for their comanda, one comanda to reprint, and "marcar
 * impreso", which moves the order to EN_PREPARACION. Stock moves when the order is taken
 * ({@link PedidosService#tomar}); printing only discounts, once, an order taken before that rule.
 */
@Service
@Validated
@RequiredArgsConstructor
public class ColaImpresionService {

    private final PedidoRepository pedidos;
    private final RecetasProductos productos;
    private final StockDePedidos stock;
    private final Clock clock;
    private final ApplicationEventPublisher eventos;

    /**
     * Today's orders in TOMADO never printed, oldest first, with the full grid. The counter app prints
     * them and calls {@link #marcarImpreso}. Orders of earlier days are left out: they are never printed
     * by surprise the next night; one that went back to TOMADO (S2) was printed and is not printed again
     * by itself (reprinting is {@link #comanda}).
     */
    @Transactional(readOnly = true)
    public List<ComandaImpresion> colaImpresion() {
        List<ProductoDeComanda> comanda = productos.productosDeComanda();
        return pedidos.findDelDiaSinImprimirEnEstado(DiaDeNegocio.fecha(clock.instant()), EstadoPedido.TOMADO).stream()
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
     * The comanda came out (S6): TOMADO → EN_PREPARACION. Its stock already left when it was taken;
     * only on the first print of an order taken before that rule (no PEDIDO movement yet) the
     * idempotent discount runs here, with the order row locked, and its warnings are stored.
     * Reprinting, also of an order that went back to TOMADO, never moves stock nor the state and
     * answers the stored warnings. 409 when cancelled. Only the first print publishes
     * {@link PedidoCambiado.Tipo#IMPRESO} (S2): a reprint changed nothing.
     */
    @Transactional
    public PedidoVista marcarImpreso(@NotNull Long id, @NotNull Long usuarioId, String origen) {
        Pedido p = pedidos.lockById(id).orElseThrow(() -> PedidosService.noExiste(id));
        boolean primeraVez = p.marcarImpreso(clock.instant());
        if (primeraVez) {
            ResultadoPedidoStock r = stock.descontarPedido(p.getId(), p.getNumeroDelDia(),
                    PedidosService.cantidadesStock(p), usuarioId);
            if (!r.yaDescontado()) {
                p.registrarAvisosStock(r.avisos());
            }
        }
        Pedido guardado = pedidos.saveAndFlush(p);
        if (primeraVez) {
            eventos.publishEvent(PedidosService.cambio(PedidoCambiado.Tipo.IMPRESO, guardado, origen));
        }
        return PedidosVistas.vista(guardado);
    }
}
