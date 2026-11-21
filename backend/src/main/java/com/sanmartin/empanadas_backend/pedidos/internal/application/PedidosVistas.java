package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.pedidos.internal.application.query.FilaComanda;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoComboVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoLineaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaDeNegocio;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.PedidoLinea;
import com.sanmartin.empanadas_backend.productos.ProductoDeComanda;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** How an order is shown: its view and the grid of its printed comanda. */
final class PedidosVistas {

    private PedidosVistas() {
    }

    static PedidoVista vista(Pedido p) {
        List<PedidoLineaVista> lineas = p.getLineas().stream()
                .map(l -> new PedidoLineaVista(l.getProductoId(), l.getNombre(), l.getNombreCorto(), l.getHorno(),
                        l.getFrita(), l.getPrecioUnidad()))
                .toList();
        List<PedidoComboVista> combos = p.getCombos().stream()
                .map(c -> new PedidoComboVista(c.getComboId(), c.getNombre(), c.getCantidad(), c.getPrecio(), c.getVeces()))
                .toList();
        return new PedidoVista(p.getId(), p.getNumeroDelDia(), p.getFecha(), p.getCanal(), p.getRetiraA(),
                p.getRetiraA() == null, DiaDeNegocio.hora(p.getCreadoEn()), p.getNombre(), p.getTelefono(),
                p.getEstado(), p.getPago(), p.getMedioPago(), p.isUsarCombos(), p.getTotal(), p.getTotalPorUnidad(),
                p.getTotalPorUnidad() - p.getTotal(), combos, lineas, p.cantidadEmpanadas(), p.horno(), p.fritas(),
                p.getAvisosStock(), p.getImpresoEn(), p.getCobradoEn(), p.getRetiradoEn(), p.getCanceladoEn(),
                p.getCreadoEn());
    }

    /** Every comanda row with the order's counts, then the order's products no longer in the comanda. */
    static List<FilaComanda> grilla(Pedido p, List<ProductoDeComanda> comanda) {
        Map<Long, PedidoLinea> porProducto = new HashMap<>();
        p.getLineas().forEach(l -> porProducto.put(l.getProductoId(), l));
        List<FilaComanda> filas = new ArrayList<>();
        Set<Long> puestos = new HashSet<>();
        for (ProductoDeComanda fila : comanda) {
            PedidoLinea l = porProducto.get(fila.id());
            filas.add(new FilaComanda(fila.id(), fila.nombreCorto(), l == null ? 0 : l.getHorno(),
                    l == null ? 0 : l.getFrita()));
            puestos.add(fila.id());
        }
        for (PedidoLinea l : p.getLineas()) {
            if (!puestos.contains(l.getProductoId())) {
                filas.add(new FilaComanda(l.getProductoId(), l.getNombreCorto(), l.getHorno(), l.getFrita()));
            }
        }
        return filas;
    }
}
