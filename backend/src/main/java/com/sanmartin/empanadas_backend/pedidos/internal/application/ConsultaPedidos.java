package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaDeNegocio;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.PedidoRepository;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Clock;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

/** Reading the orders of the counter (S5): tonight's list and one order. Staff and owner (D5). */
@Service
@Validated
@RequiredArgsConstructor
public class ConsultaPedidos {

    private final PedidoRepository pedidos;
    private final Clock clock;

    /**
     * Tonight's orders (S5), all of them: first the ones still in the night's work by the time they
     * are due (the pickup time, or the time it was taken for Mostrador, so both interleave), then the
     * picked up ones and last the cancelled ones, each group by that same time; ties by number.
     */
    @Transactional(readOnly = true)
    public List<PedidoVista> deLaNoche() {
        return pedidos.findDelDia(DiaDeNegocio.fecha(clock.instant())).stream()
                .sorted(Comparator.comparingInt(ConsultaPedidos::grupo)
                        .thenComparing(ConsultaPedidos::horaDebida)
                        .thenComparingInt(Pedido::getNumeroDelDia))
                .map(PedidosVistas::vista)
                .toList();
    }

    @Transactional(readOnly = true)
    public PedidoVista pedido(@NotNull Long id) {
        return PedidosVistas.vista(pedidos.findById(id).orElseThrow(() -> PedidosService.noExiste(id)));
    }

    private static int grupo(Pedido p) {
        return switch (p.getEstado()) {
            case RETIRADO -> 1;
            case CANCELADO -> 2;
            default -> 0;
        };
    }

    /** When it is due: the pickup time, or when it was taken for Mostrador. */
    private static LocalTime horaDebida(Pedido p) {
        return p.getRetiraA() != null ? p.getRetiraA() : DiaDeNegocio.horaExacta(p.getCreadoEn());
    }
}
