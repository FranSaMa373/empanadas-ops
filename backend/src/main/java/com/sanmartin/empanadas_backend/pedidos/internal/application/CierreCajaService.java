package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CantidadPorEstado;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CierreCajaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CierreRegistrado;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoSinCobrar;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.CierreCaja;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaDeNegocio;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPago;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.MedioPago;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.CierreCajaRepository;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.NumerosDelDiaRepository;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.PedidoRepository;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.usuarios.NombresUsuarios;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The cash close of a business day (S7, "simple"): what the paid orders say should be in Mercado
 * Pago and in cash, what the owner counted, the difference. Owner only (D5). A day closes once;
 * after that its payments no longer move (see {@link PedidosService#cobrar}).
 */
@Service
@Validated
@RequiredArgsConstructor
public class CierreCajaService {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PedidoRepository pedidos;
    private final CierreCajaRepository cierres;
    private final NumerosDelDiaRepository numeros;
    private final NombresUsuarios nombres;
    private final Clock clock;

    /** @param fecha null = today */
    @Transactional(readOnly = true)
    public CierreCajaVista vista(LocalDate fecha) {
        LocalDate dia = fecha == null ? hoy() : fecha;
        return vistaDe(dia, cierres.findByFecha(dia).orElse(null));
    }

    /**
     * Stores the close of {@code fecha} (null = today) with the amounts expected right now. Days
     * that have not started cannot be closed; earlier days can (a forgotten close).
     */
    @Transactional
    public CierreCajaVista cerrar(LocalDate fecha, Long contadoMp, Long contadoEfectivo, String nota,
                                  @NotNull Long usuarioId) {
        LocalDate dia = fecha == null ? hoy() : fecha;
        if (dia.isAfter(hoy())) {
            throw new DatoInvalidoException("No se puede cerrar la caja de un día que todavía no llegó");
        }
        numeros.bloquearCaja(dia);
        if (cierres.existsByFecha(dia)) {
            throw yaCerrada(dia);
        }
        CierreCaja cierre = new CierreCaja(dia, pedidos.sumaCobrada(dia, MedioPago.MERCADO_PAGO),
                pedidos.sumaCobrada(dia, MedioPago.EFECTIVO), contadoMp, contadoEfectivo, nota, usuarioId);
        try {
            cierre = cierres.saveAndFlush(cierre);
        } catch (DataIntegrityViolationException e) {
            throw yaCerrada(dia);
        }
        return vistaDe(dia, cierre);
    }

    private CierreCajaVista vistaDe(LocalDate dia, CierreCaja cierre) {
        List<Pedido> delDia = pedidos.findDelDia(dia);
        Map<EstadoPedido, Integer> cantidades = new EnumMap<>(EstadoPedido.class);
        delDia.forEach(p -> cantidades.merge(p.getEstado(), 1, Integer::sum));
        List<CantidadPorEstado> porEstado = Arrays.stream(EstadoPedido.values())
                .map(e -> new CantidadPorEstado(e, cantidades.getOrDefault(e, 0)))
                .toList();
        List<PedidoSinCobrar> sinCobrar = delDia.stream()
                .filter(p -> p.getEstado() != EstadoPedido.CANCELADO && p.getPago() == EstadoPago.SIN_PAGAR)
                .map(p -> new PedidoSinCobrar(p.getId(), p.getNumeroDelDia(), p.getNombre(), p.getEstado(), p.getTotal()))
                .toList();
        long mp = pedidos.sumaCobrada(dia, MedioPago.MERCADO_PAGO);
        long efectivo = pedidos.sumaCobrada(dia, MedioPago.EFECTIVO);
        int activos = (int) delDia.stream().filter(p -> p.getEstado() != EstadoPedido.CANCELADO).count();
        return new CierreCajaVista(dia, mp, efectivo, mp + efectivo, activos, porEstado, sinCobrar,
                sinCobrar.stream().mapToLong(PedidoSinCobrar::total).sum(), registrado(cierre));
    }

    private CierreRegistrado registrado(CierreCaja c) {
        if (c == null) {
            return null;
        }
        String quien = nombres.nombresDe(Set.of(c.getCerradoPor())).getOrDefault(c.getCerradoPor(), "Usuario eliminado");
        return new CierreRegistrado(c.getEsperadoMp(), c.getEsperadoEfectivo(), c.getContadoMp(), c.getContadoEfectivo(),
                c.getDiferenciaMp(), c.getDiferenciaEfectivo(), c.diferenciaTotal(), c.getNota(), quien,
                c.getCreadoEn());
    }

    private LocalDate hoy() {
        return DiaDeNegocio.fecha(clock.instant());
    }

    private static ConflictoException yaCerrada(LocalDate dia) {
        return new ConflictoException("La caja del %s ya está cerrada".formatted(dia.format(FECHA)));
    }
}
