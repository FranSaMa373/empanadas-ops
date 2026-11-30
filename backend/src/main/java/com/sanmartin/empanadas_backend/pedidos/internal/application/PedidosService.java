package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.catalogo.CantidadProducto;
import com.sanmartin.empanadas_backend.catalogo.LineaPrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.PrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.PreciosPedidos;
import com.sanmartin.empanadas_backend.pedidos.PedidoCambiado;
import com.sanmartin.empanadas_backend.pedidos.PedidoCambiado.Tipo;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CotizacionPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.DatosTomaPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoComboVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.ProductoTomaPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.ComboDelPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaDeNegocio;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaSemana;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.JornadaSemanal;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.LineaNueva;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.MedioPago;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.CierreCajaRepository;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.NumerosDelDiaRepository;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.PedidoRepository;
import com.sanmartin.empanadas_backend.productos.ProductoDeComanda;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.stock.CantidadProductoPedido;
import com.sanmartin.empanadas_backend.stock.ResultadoPedidoStock;
import com.sanmartin.empanadas_backend.stock.StockDePedidos;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orders of the counter (S4, S9, S12, P1, D1–D3). Staff and owner take them, move them and charge
 * them (D5); the week's opening hours are {@link JornadaService}. Reading them is {@link ConsultaPedidos};
 * the print queue and "marcar impreso" (S6) are {@link ColaImpresionService}.
 *
 * <p>Every transition loads the order with its row locked (SELECT … FOR UPDATE) and checks the
 * current state there, so no optimistic version is needed in the requests: two counters pressing
 * at once run one after the other and the second gets the 409 of the state the first left. The
 * stock of an order is taken when it is created (in the same transaction, before anyone else can
 * see it) and given back on cancel under the order's lock, as the stock port asks. Printing and
 * moving between states never move stock.
 *
 * <p>Every change publishes a {@link PedidoCambiado} inside its transaction (S2); {@code origen} is the
 * requesting tab's id, echoed in the event (null = none).
 */
@Service
@Validated
@RequiredArgsConstructor
public class PedidosService {

    static final String SIN_EMPANADAS = "El pedido no tiene empanadas";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PedidoRepository pedidos;
    private final NumerosDelDiaRepository numeros;
    private final JornadaService jornada;
    private final CierreCajaRepository cierres;
    private final PreciosPedidos precios;
    private final RecetasProductos productos;
    private final StockDePedidos stock;
    private final Clock clock;
    private final ApplicationEventPublisher eventos;

    // ---------- order screen ----------

    /** Clock, pickup times, next number and products of the order screen (S1). */
    @Transactional(readOnly = true)
    public DatosTomaPedido datosToma() {
        Instant ahora = clock.instant();
        LocalDate fecha = DiaDeNegocio.fecha(ahora);
        DiaSemana hoy = DiaSemana.de(fecha.getDayOfWeek());
        JornadaSemanal semana = jornada.semana();
        LocalTime hora = DiaDeNegocio.hora(ahora);
        List<String> horarios = semana.horariosDisponibles(hoy, DiaDeNegocio.horaExacta(ahora)).stream()
                .map(h -> h.format(HH_MM)).toList();
        List<ProductoDeComanda> deComanda = productos.productosDeComanda();
        Map<Long, BigDecimal> saldos = stock.saldosDeProductos(
                deComanda.stream().map(ProductoDeComanda::id).collect(Collectors.toSet()));
        List<ProductoTomaPedido> filas = deComanda.stream()
                .map(p -> new ProductoTomaPedido(p.id(), p.nombre(), p.nombreCorto(), p.orden(),
                        saldos.getOrDefault(p.id(), BigDecimal.ZERO)))
                .toList();
        return new DatosTomaPedido(fecha, hora, JornadaService.intervalos(semana.intervalos(hoy)), horarios,
                numeros.proximo(fecha), filas);
    }

    /** The live price of the screen (S12): nothing is stored. An order without empanadas costs 0. */
    @Transactional(readOnly = true)
    public CotizacionPedido cotizar(List<LineaTomada> lineas, Boolean usarCombos) {
        Map<Long, int[]> porProducto = sumarPorProducto(lineas);
        int horno = porProducto.values().stream().mapToInt(c -> c[0]).sum();
        int fritas = porProducto.values().stream().mapToInt(c -> c[1]).sum();
        if (porProducto.isEmpty()) {
            return new CotizacionPedido(0L, 0L, 0L, List.of(), 0, 0, 0, false);
        }
        PrecioOptimo precio = precios.precioDe(cantidades(porProducto), usarCombos == null || usarCombos,
                DiaDeNegocio.fecha(clock.instant()));
        return new CotizacionPedido(precio.total(), precio.totalPorUnidad(), precio.totalPorUnidad() - precio.total(),
                precio.combos().stream().map(c -> new PedidoComboVista(c.comboId(), c.nombre(), c.cantidad(),
                        c.precio(), c.veces())).toList(),
                horno + fritas, horno, fritas, precio.limiteSuperado());
    }

    // ---------- taking an order ----------

    /**
     * A new order in TOMADO: it waits in the print queue (S6). Priced now with the summed quantity
     * per product and the combos applied automatically unless {@code usarCombos} is false ("Quitar
     * combo"); prices, combos, totals and names are frozen on it (D3). Its empanadas leave stock now
     * ("Al tomar el pedido"), producing the shortfall without ever blocking (S3); the warnings are
     * stored on it.
     *
     * @param retiraA     null = Mostrador; otherwise a 5-minute slot after now inside today's intervals (S15)
     * @param usarCombos  null = true
     * @param usuarioId   who took it
     * @param origen      the requesting tab, echoed in the {@link PedidoCambiado}; null = none
     */
    @Transactional
    public PedidoVista tomar(List<LineaTomada> lineas, LocalTime retiraA, String nombre, String telefono,
                             Boolean usarCombos, @NotNull Long usuarioId, String origen) {
        Map<Long, int[]> porProducto = sumarPorProducto(lineas);
        if (porProducto.isEmpty()) {
            throw new DatoInvalidoException(SIN_EMPANADAS);
        }
        Instant ahora = clock.instant();
        jornada.semana().validarRetiro(DiaSemana.de(DiaDeNegocio.fecha(ahora).getDayOfWeek()), retiraA,
                DiaDeNegocio.horaExacta(ahora));
        boolean conCombos = usarCombos == null || usarCombos;
        PrecioOptimo precio = precios.precioDe(cantidades(porProducto), conCombos, DiaDeNegocio.fecha(ahora));

        Map<Long, ProductoDeComanda> comanda = comandaPorId();
        Map<Long, Long> precioUnidad = precio.lineas().stream()
                .collect(Collectors.toMap(LineaPrecioOptimo::productoId, LineaPrecioOptimo::precioUnidad, (a, b) -> a));
        List<LineaNueva> nuevas = new ArrayList<>();
        porProducto.forEach((productoId, c) -> {
            ProductoDeComanda p = comanda.get(productoId);
            if (p == null) {
                throw new ConflictoException("El producto %d no está activo".formatted(productoId));
            }
            nuevas.add(new LineaNueva(productoId, p.nombre(), p.nombreCorto(), c[0], c[1],
                    precioUnidad.getOrDefault(productoId, 0L)));
        });
        List<ComboDelPedido> combos = precio.combos().stream()
                .map(c -> new ComboDelPedido(c.comboId(), c.nombre(), c.cantidad(), c.precio(), c.veces()))
                .toList();

        LocalDate fecha = DiaDeNegocio.fecha(ahora);
        // Last: the day's number stays locked only while the order is saved.
        int numero = numeros.tomarSiguiente(fecha);
        Pedido pedido = pedidos.saveAndFlush(Pedido.tomar(fecha, numero, retiraA, nombre, telefono, conCombos, nuevas,
                precio.total(), precio.totalPorUnidad(), combos, usuarioId));
        ResultadoPedidoStock r = stock.descontarPedido(pedido.getId(), numero, cantidadesStock(pedido), usuarioId);
        pedido.registrarAvisosStock(r.avisos());
        return guardar(pedido, Tipo.TOMADO, origen);
    }

    // ---------- transitions (S4) ----------

    @Transactional
    public PedidoVista listo(@NotNull Long id, String origen) {
        Pedido p = bloquear(id);
        p.listo();
        return guardar(p, Tipo.ESTADO_CAMBIADO, origen);
    }

    /** One column back (S2); never from RETIRADO or CANCELADO. Stock and printing untouched. */
    @Transactional
    public PedidoVista volver(@NotNull Long id, String origen) {
        Pedido p = bloquear(id);
        p.volver();
        return guardar(p, Tipo.ESTADO_CAMBIADO, origen);
    }

    /** TOMADO → EN_PREPARACION without printing, for an order already printed (S2). No stock. */
    @Transactional
    public PedidoVista preparar(@NotNull Long id, String origen) {
        Pedido p = bloquear(id);
        p.preparar();
        return guardar(p, Tipo.ESTADO_CAMBIADO, origen);
    }

    @Transactional
    public PedidoVista retirado(@NotNull Long id, String origen) {
        Pedido p = bloquear(id);
        p.retirar(clock.instant());
        return guardar(p, Tipo.ESTADO_CAMBIADO, origen);
    }

    /** Paid, independent of the preparation (S4). 409 once the day's cash is closed. */
    @Transactional
    public PedidoVista cobrar(@NotNull Long id, MedioPago medio, String origen) {
        Pedido p = bloquear(id);
        cajaAbierta(p.getFecha());
        p.cobrar(medio, clock.instant());
        return guardar(p, Tipo.COBRADO, origen);
    }

    /** A payment recorded by mistake. 409 once the day's cash is closed. */
    @Transactional
    public PedidoVista anularCobro(@NotNull Long id, String origen) {
        Pedido p = bloquear(id);
        cajaAbierta(p.getFecha());
        p.anularCobro();
        return guardar(p, Tipo.COBRO_ANULADO, origen);
    }

    /**
     * A mistake (D2): the order gives back whatever empanadas it took, printed or not (the automatic
     * production stays). One taken before stock moved at creation and never printed took nothing.
     */
    @Transactional
    public PedidoVista cancelar(@NotNull Long id, @NotNull Long usuarioId, String origen) {
        Pedido p = bloquear(id);
        p.cancelar(clock.instant());
        stock.devolverPedido(p.getId(), p.getNumeroDelDia(), usuarioId);
        return guardar(p, Tipo.CANCELADO, origen);
    }

    // ---------- helpers ----------

    /** Saves the change and announces it; listeners that act after commit never see a rolled-back one. */
    private PedidoVista guardar(Pedido p, Tipo tipo, String origen) {
        Pedido guardado = pedidos.saveAndFlush(p);
        eventos.publishEvent(cambio(tipo, guardado, origen));
        return PedidosVistas.vista(guardado);
    }

    static PedidoCambiado cambio(Tipo tipo, Pedido p, String origen) {
        return new PedidoCambiado(tipo, p.getId(), p.getNumeroDelDia(), p.getEstado().name(), origen);
    }

    /** Locks the day's cash against its close (see {@link NumerosDelDiaRepository#bloquearCaja}). */
    private void cajaAbierta(LocalDate fecha) {
        numeros.bloquearCaja(fecha);
        if (cierres.existsByFecha(fecha)) {
            throw new ConflictoException("La caja del %s ya está cerrada".formatted(fecha.format(FECHA)));
        }
    }

    private Pedido bloquear(Long id) {
        return pedidos.lockById(id).orElseThrow(() -> noExiste(id));
    }

    static NoEncontradoException noExiste(Long id) {
        return new NoEncontradoException("No existe el pedido %d".formatted(id));
    }

    /** Product → {oven, fried}, in the order they first appear; rows with 0 and 0 are dropped. */
    private static Map<Long, int[]> sumarPorProducto(List<LineaTomada> lineas) {
        Map<Long, int[]> porProducto = new LinkedHashMap<>();
        for (LineaTomada l : lineas == null ? List.<LineaTomada>of() : lineas) {
            if (l == null || l.productoId() == null) {
                throw new DatoInvalidoException("Falta el producto de una línea");
            }
            int horno = l.horno() == null ? 0 : l.horno();
            int frita = l.frita() == null ? 0 : l.frita();
            if (horno < 0 || frita < 0) {
                throw new DatoInvalidoException("Las cantidades no pueden ser negativas");
            }
            if (horno + frita == 0) {
                continue;
            }
            int[] suma = porProducto.computeIfAbsent(l.productoId(), id -> new int[2]);
            suma[0] = Math.addExact(suma[0], horno);
            suma[1] = Math.addExact(suma[1], frita);
        }
        return porProducto;
    }

    static List<CantidadProductoPedido> cantidadesStock(Pedido p) {
        return p.getLineas().stream().map(l -> new CantidadProductoPedido(l.getProductoId(), l.cantidad())).toList();
    }

    private static List<CantidadProducto> cantidades(Map<Long, int[]> porProducto) {
        List<CantidadProducto> cantidades = new ArrayList<>();
        porProducto.forEach((id, c) -> cantidades.add(new CantidadProducto(id, c[0] + c[1])));
        return cantidades;
    }

    private Map<Long, ProductoDeComanda> comandaPorId() {
        return productos.productosDeComanda().stream()
                .collect(Collectors.toMap(ProductoDeComanda::id, Function.identity()));
    }
}
