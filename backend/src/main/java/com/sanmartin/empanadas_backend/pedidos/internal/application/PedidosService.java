package com.sanmartin.empanadas_backend.pedidos.internal.application;

import com.sanmartin.empanadas_backend.catalogo.CantidadProducto;
import com.sanmartin.empanadas_backend.catalogo.LineaPrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.PrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.PreciosPedidos;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.ComandaImpresion;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CotizacionPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.DatosTomaPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.FilaComanda;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.HorarioPedidos;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoComboVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoLineaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.ProductoTomaPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.ComboDelPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaDeNegocio;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.EstadoPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.HorarioJornada;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.LineaNueva;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.MedioPago;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.Pedido;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.PedidoLinea;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.CierreCajaRepository;
import com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence.ConfiguracionPedidosRepository;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orders of the counter (S4, S6, S9, S12, P1, D1–D3). Staff and owner take them, print them, move
 * them and charge them (D5); only the owner changes the opening hours.
 *
 * <p>Every transition loads the order with its row locked (SELECT … FOR UPDATE) and checks the
 * current state there, so no optimistic version is needed in the requests: two counters pressing
 * at once run one after the other and the second gets the 409 of the state the first left. The
 * stock of an order is taken (print) and given back (cancel) under that same lock, as the stock
 * port asks.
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
    private final ConfiguracionPedidosRepository configuracion;
    private final CierreCajaRepository cierres;
    private final PreciosPedidos precios;
    private final RecetasProductos productos;
    private final StockDePedidos stock;
    private final Clock clock;

    // ---------- order screen ----------

    /** Clock, pickup times, next number and products of the order screen (S1). */
    @Transactional(readOnly = true)
    public DatosTomaPedido datosToma() {
        Instant ahora = clock.instant();
        HorarioJornada horario = horario();
        LocalTime hora = DiaDeNegocio.hora(ahora);
        List<String> horarios = horario.horariosDisponibles(DiaDeNegocio.horaExacta(ahora)).stream()
                .map(h -> h.format(HH_MM)).toList();
        List<ProductoDeComanda> deComanda = productos.productosDeComanda();
        Map<Long, BigDecimal> saldos = stock.saldosDeProductos(
                deComanda.stream().map(ProductoDeComanda::id).collect(Collectors.toSet()));
        List<ProductoTomaPedido> filas = deComanda.stream()
                .map(p -> new ProductoTomaPedido(p.id(), p.nombre(), p.nombreCorto(), p.orden(),
                        saldos.getOrDefault(p.id(), BigDecimal.ZERO)))
                .toList();
        LocalDate fecha = DiaDeNegocio.fecha(ahora);
        return new DatosTomaPedido(fecha, hora, horario.apertura(), horario.cierre(), horarios,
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
        PrecioOptimo precio = precios.precioDe(cantidades(porProducto), usarCombos == null || usarCombos);
        return new CotizacionPedido(precio.total(), precio.totalPorUnidad(), precio.totalPorUnidad() - precio.total(),
                precio.combos().stream().map(c -> new PedidoComboVista(c.comboId(), c.nombre(), c.cantidad(),
                        c.precio(), c.veces())).toList(),
                horno + fritas, horno, fritas, precio.limiteSuperado());
    }

    // ---------- opening hours (P1) ----------

    @Transactional(readOnly = true)
    public HorarioPedidos horarioPedidos() {
        HorarioJornada h = horario();
        return new HorarioPedidos(h.apertura(), h.cierre());
    }

    @Transactional
    public HorarioPedidos actualizarHorario(LocalTime apertura, LocalTime cierre) {
        HorarioJornada h = new HorarioJornada(apertura, cierre);
        configuracion.guardar(h.apertura(), h.cierre(), clock.instant());
        return new HorarioPedidos(h.apertura(), h.cierre());
    }

    // ---------- taking an order ----------

    /**
     * A new order in TOMADO: it waits in the print queue (S6). Priced now with the summed quantity
     * per product and the combos applied automatically unless {@code usarCombos} is false ("Quitar
     * combo"); prices, combos, totals and names are frozen on it (D3).
     *
     * @param retiraA     null = Mostrador; otherwise a 15-minute slot after now and up to the closing
     * @param usarCombos  null = true
     * @param usuarioId   who took it
     */
    @Transactional
    public PedidoVista tomar(List<LineaTomada> lineas, LocalTime retiraA, String nombre, String telefono,
                             Boolean usarCombos, @NotNull Long usuarioId) {
        Map<Long, int[]> porProducto = sumarPorProducto(lineas);
        if (porProducto.isEmpty()) {
            throw new DatoInvalidoException(SIN_EMPANADAS);
        }
        Instant ahora = clock.instant();
        horario().validarRetiro(retiraA, DiaDeNegocio.horaExacta(ahora));
        boolean conCombos = usarCombos == null || usarCombos;
        PrecioOptimo precio = precios.precioDe(cantidades(porProducto), conCombos);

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
        Pedido pedido = Pedido.tomar(fecha, numero, retiraA, nombre, telefono, conCombos, nuevas, precio.total(),
                precio.totalPorUnidad(), combos, usuarioId);
        return vista(pedidos.saveAndFlush(pedido));
    }

    // ---------- reading ----------

    /**
     * Tonight's orders (S5), all of them: first the ones still in the night's work by the time they
     * are due (the pickup time, or the time it was taken for Mostrador, so both interleave), then the
     * picked up ones and last the cancelled ones, each group by that same time; ties by number.
     */
    @Transactional(readOnly = true)
    public List<PedidoVista> deLaNoche() {
        return pedidos.findDelDia(hoy()).stream()
                .sorted(Comparator.comparingInt(PedidosService::grupo)
                        .thenComparing(PedidosService::horaDebida)
                        .thenComparingInt(Pedido::getNumeroDelDia))
                .map(this::vista)
                .toList();
    }

    @Transactional(readOnly = true)
    public PedidoVista pedido(@NotNull Long id) {
        return vista(cargar(id));
    }

    /**
     * The print queue (S6): today's orders in TOMADO, oldest first, with the full grid. The counter
     * app prints them and calls {@link #marcarImpreso}. Orders of earlier days are left out: they are
     * never printed by surprise the next night.
     */
    @Transactional(readOnly = true)
    public List<ComandaImpresion> colaImpresion() {
        List<ProductoDeComanda> comanda = productos.productosDeComanda();
        return pedidos.findDelDiaEnEstado(hoy(), EstadoPedido.TOMADO).stream()
                .map(p -> new ComandaImpresion(vista(p), grilla(p, comanda)))
                .toList();
    }

    /** To reprint from the Comandas screen. */
    @Transactional(readOnly = true)
    public ComandaImpresion comanda(@NotNull Long id) {
        Pedido p = cargar(id);
        return new ComandaImpresion(vista(p), grilla(p, productos.productosDeComanda()));
    }

    // ---------- transitions (S4) ----------

    /**
     * The comanda came out (S6): TOMADO → EN_PREPARACION and its empanadas leave stock, producing the
     * shortfall without ever blocking (S3); the warnings are stored and returned. Printing again
     * changes nothing and answers the same warnings. 409 when cancelled.
     */
    @Transactional
    public PedidoVista marcarImpreso(@NotNull Long id, @NotNull Long usuarioId) {
        Pedido p = bloquear(id);
        if (p.marcarImpreso(clock.instant())) {
            ResultadoPedidoStock r = stock.descontarPedido(p.getId(), p.getNumeroDelDia(), cantidadesStock(p), usuarioId);
            p.registrarAvisosStock(r.avisos());
        }
        return vista(pedidos.saveAndFlush(p));
    }

    @Transactional
    public PedidoVista listo(@NotNull Long id) {
        Pedido p = bloquear(id);
        p.listo();
        return vista(pedidos.saveAndFlush(p));
    }

    @Transactional
    public PedidoVista retirado(@NotNull Long id) {
        Pedido p = bloquear(id);
        p.retirar(clock.instant());
        return vista(pedidos.saveAndFlush(p));
    }

    /** Paid, independent of the preparation (S4). 409 once the day's cash is closed. */
    @Transactional
    public PedidoVista cobrar(@NotNull Long id, MedioPago medio) {
        Pedido p = bloquear(id);
        cajaAbierta(p.getFecha());
        p.cobrar(medio, clock.instant());
        return vista(pedidos.saveAndFlush(p));
    }

    /** A payment recorded by mistake. 409 once the day's cash is closed. */
    @Transactional
    public PedidoVista anularCobro(@NotNull Long id) {
        Pedido p = bloquear(id);
        cajaAbierta(p.getFecha());
        p.anularCobro();
        return vista(pedidos.saveAndFlush(p));
    }

    /** A mistake (D2): a printed order gives its empanadas back (the automatic production stays). */
    @Transactional
    public PedidoVista cancelar(@NotNull Long id, @NotNull Long usuarioId) {
        Pedido p = bloquear(id);
        if (p.cancelar(clock.instant())) {
            stock.devolverPedido(p.getId(), p.getNumeroDelDia(), usuarioId);
        }
        return vista(pedidos.saveAndFlush(p));
    }

    // ---------- helpers ----------

    private HorarioJornada horario() {
        LocalTime apertura = configuracion.apertura().orElse(HorarioJornada.POR_DEFECTO.apertura());
        LocalTime cierre = configuracion.cierre().orElse(HorarioJornada.POR_DEFECTO.cierre());
        return new HorarioJornada(apertura, cierre);
    }

    private LocalDate hoy() {
        return DiaDeNegocio.fecha(clock.instant());
    }

    /** Locks the day's cash against its close (see {@link NumerosDelDiaRepository#bloquearCaja}). */
    private void cajaAbierta(LocalDate fecha) {
        numeros.bloquearCaja(fecha);
        if (cierres.existsByFecha(fecha)) {
            throw new ConflictoException("La caja del %s ya está cerrada".formatted(fecha.format(FECHA)));
        }
    }

    private Pedido cargar(Long id) {
        return pedidos.findById(id).orElseThrow(() -> noExiste(id));
    }

    private Pedido bloquear(Long id) {
        return pedidos.lockById(id).orElseThrow(() -> noExiste(id));
    }

    private static NoEncontradoException noExiste(Long id) {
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

    private static List<CantidadProducto> cantidades(Map<Long, int[]> porProducto) {
        List<CantidadProducto> cantidades = new ArrayList<>();
        porProducto.forEach((id, c) -> cantidades.add(new CantidadProducto(id, c[0] + c[1])));
        return cantidades;
    }

    private static List<CantidadProductoPedido> cantidadesStock(Pedido p) {
        return p.getLineas().stream().map(l -> new CantidadProductoPedido(l.getProductoId(), l.cantidad())).toList();
    }

    private Map<Long, ProductoDeComanda> comandaPorId() {
        return productos.productosDeComanda().stream()
                .collect(Collectors.toMap(ProductoDeComanda::id, Function.identity()));
    }

    /** Every comanda row with the order's counts, then the order's products no longer in the comanda. */
    private static List<FilaComanda> grilla(Pedido p, List<ProductoDeComanda> comanda) {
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

    PedidoVista vista(Pedido p) {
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
}
