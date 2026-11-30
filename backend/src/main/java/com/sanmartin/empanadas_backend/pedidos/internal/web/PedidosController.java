package com.sanmartin.empanadas_backend.pedidos.internal.web;

import com.sanmartin.empanadas_backend.pedidos.internal.application.CierreCajaService;
import com.sanmartin.empanadas_backend.pedidos.internal.application.ColaImpresionService;
import com.sanmartin.empanadas_backend.pedidos.internal.application.ConsultaPedidos;
import com.sanmartin.empanadas_backend.pedidos.internal.application.LineaTomada;
import com.sanmartin.empanadas_backend.pedidos.internal.application.JornadaService;
import com.sanmartin.empanadas_backend.pedidos.internal.application.PedidosService;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CierreCajaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.ComandaImpresion;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CotizacionPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.DatosTomaPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.JornadaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaJornada;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.IntervaloJornada;
import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * Orders of the counter. Staff and owner (D5) take, print, move and charge them; the week's opening hours
 * ({@code /configuracion}) and the cash close ({@code /cierre}) are owner only (SecurityConfig).
 * Bodies are validated by the services, so their messages reach the screen. Every change takes an optional
 * {@code X-Origen} header (the client's tab id, {@link Origen}) that the live events echo; the stream of those
 * events is {@code GET /api/pedidos/eventos}, in {@code tablero}.
 */
@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
public class PedidosController {

    private final PedidosService service;
    private final ConsultaPedidos consulta;
    private final ColaImpresionService cola;
    private final CierreCajaService caja;
    private final JornadaService jornada;
    private final UsuarioActualProvider usuarioActual;

    // ---------- order screen ----------

    /** Clock, pickup times, next number and products of the order screen. */
    @GetMapping("/toma")
    public DatosTomaPedido toma() {
        return service.datosToma();
    }

    /** Live price with the automatic combos; stores nothing. */
    @PostMapping("/cotizacion")
    public CotizacionPedido cotizar(@RequestBody CotizarPedidoRequest request) {
        return service.cotizar(lineas(request.lineas()), request.usarCombos());
    }

    /** A new order in TOMADO, in the print queue. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public PedidoVista crear(@RequestBody CrearPedidoRequest request, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.tomar(lineas(request.lineas()), request.retiraA(), request.nombre(), request.telefono(),
                request.usarCombos(), usuarioId(), Origen.de(origen));
    }

    // ---------- reading ----------

    /** Tonight's orders: the active ones by when they are due, then picked up, then cancelled. */
    @GetMapping
    public List<PedidoVista> deLaNoche() {
        return consulta.deLaNoche();
    }

    @GetMapping("/{id}")
    public PedidoVista pedido(@PathVariable Long id) {
        return consulta.pedido(id);
    }

    /** Today's orders to print (TOMADO), oldest first, with the grid of the comanda. */
    @GetMapping("/cola-impresion")
    public List<ComandaImpresion> colaImpresion() {
        return cola.colaImpresion();
    }

    /** One comanda, to reprint. */
    @GetMapping("/{id}/comanda")
    public ComandaImpresion comanda(@PathVariable Long id) {
        return cola.comanda(id);
    }

    // ---------- states ----------

    /**
     * Printed: the first time → EN_PREPARACION (an order taken before stock moved at creation discounts
     * then, once). A reprint, also of an order that went back to TOMADO, changes nothing (S2).
     */
    @PostMapping("/{id}/impreso")
    @Idempotente
    public PedidoVista impreso(@PathVariable Long id, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return cola.marcarImpreso(id, usuarioId(), Origen.de(origen));
    }

    @PostMapping("/{id}/listo")
    @Idempotente
    public PedidoVista listo(@PathVariable Long id, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.listo(id, Origen.de(origen));
    }

    /** One column back (S2): Para retirar/En camino → En preparación → Pendiente; 409 from Retirado or Cancelado. */
    @PostMapping("/{id}/volver")
    @Idempotente
    public PedidoVista volver(@PathVariable Long id, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.volver(id, Origen.de(origen));
    }

    /** Pendiente → En preparación without printing, only for an order already printed (S2); 409 otherwise. */
    @PostMapping("/{id}/preparar")
    @Idempotente
    public PedidoVista preparar(@PathVariable Long id, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.preparar(id, Origen.de(origen));
    }

    @PostMapping("/{id}/retirado")
    @Idempotente
    public PedidoVista retirado(@PathVariable Long id, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.retirado(id, Origen.de(origen));
    }

    @PostMapping("/{id}/cobrar")
    @Idempotente
    public PedidoVista cobrar(@PathVariable Long id, @RequestBody CobrarPedidoRequest request,
                              @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.cobrar(id, request.medio(), Origen.de(origen));
    }

    @PostMapping("/{id}/anular-cobro")
    @Idempotente
    public PedidoVista anularCobro(@PathVariable Long id, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.anularCobro(id, Origen.de(origen));
    }

    @PostMapping("/{id}/cancelar")
    @Idempotente
    public PedidoVista cancelar(@PathVariable Long id, @RequestHeader(name = Origen.HEADER, required = false) String origen) {
        return service.cancelar(id, usuarioId(), Origen.de(origen));
    }

    // ---------- the week's opening hours (owner, S15) ----------

    /** The 7 days with their intervals and the days open they give. */
    @GetMapping("/configuracion")
    public JornadaVista configuracion() {
        return jornada.vista();
    }

    /** Replaces the whole week; the 7 days must come once each. */
    @PutMapping("/configuracion")
    public JornadaVista actualizarConfiguracion(@RequestBody JornadaRequest request) {
        return jornada.reemplazar(request.dias() == null ? null : request.dias().stream()
                .map(d -> d == null ? null : new DiaJornada(d.dia(), d.intervalos() == null ? null
                        : d.intervalos().stream()
                        .map(i -> i == null ? null : new IntervaloJornada(i.desde(), i.hasta()))
                        .toList()))
                .toList());
    }

    // ---------- cash close (owner) ----------

    /** @param fecha null = today */
    @GetMapping("/cierre")
    public CierreCajaVista cierre(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate fecha) {
        return caja.vista(fecha);
    }

    /** A day closes once (409 after). */
    @PostMapping("/cierre")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public CierreCajaVista cerrar(@RequestBody CerrarCajaRequest request) {
        return caja.cerrar(request.fecha(), request.contadoMp(), request.contadoEfectivo(), request.nota(), usuarioId());
    }

    // ---------- helpers ----------

    private static List<LineaTomada> lineas(List<LineaPedidoRequest> lineas) {
        return lineas == null ? List.of() : lineas.stream()
                .map(l -> l == null ? null : new LineaTomada(l.productoId(), l.horno(), l.frita()))
                .toList();
    }

    private Long usuarioId() {
        return usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"))
                .id();
    }
}
