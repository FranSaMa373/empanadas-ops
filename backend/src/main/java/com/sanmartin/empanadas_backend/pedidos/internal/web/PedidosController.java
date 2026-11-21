package com.sanmartin.empanadas_backend.pedidos.internal.web;

import com.sanmartin.empanadas_backend.pedidos.internal.application.CierreCajaService;
import com.sanmartin.empanadas_backend.pedidos.internal.application.ColaImpresionService;
import com.sanmartin.empanadas_backend.pedidos.internal.application.ConsultaPedidos;
import com.sanmartin.empanadas_backend.pedidos.internal.application.LineaTomada;
import com.sanmartin.empanadas_backend.pedidos.internal.application.PedidosService;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CierreCajaVista;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.ComandaImpresion;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.CotizacionPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.DatosTomaPedido;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.HorarioPedidos;
import com.sanmartin.empanadas_backend.pedidos.internal.application.query.PedidoVista;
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
 * Orders of the counter. Staff and owner (D5) take, print, move and charge them; the opening hours
 * ({@code /configuracion}) and the cash close ({@code /cierre}) are owner only (SecurityConfig).
 * Bodies are validated by the services, so their messages reach the screen.
 */
@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
public class PedidosController {

    private final PedidosService service;
    private final ConsultaPedidos consulta;
    private final ColaImpresionService cola;
    private final CierreCajaService caja;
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
    public PedidoVista crear(@RequestBody CrearPedidoRequest request) {
        return service.tomar(lineas(request.lineas()), request.retiraA(), request.nombre(), request.telefono(),
                request.usarCombos(), usuarioId());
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

    /** Printed: → EN_PREPARACION and its empanadas leave stock (once); returns the stock warnings. */
    @PostMapping("/{id}/impreso")
    @Idempotente
    public PedidoVista impreso(@PathVariable Long id) {
        return cola.marcarImpreso(id, usuarioId());
    }

    @PostMapping("/{id}/listo")
    @Idempotente
    public PedidoVista listo(@PathVariable Long id) {
        return service.listo(id);
    }

    @PostMapping("/{id}/retirado")
    @Idempotente
    public PedidoVista retirado(@PathVariable Long id) {
        return service.retirado(id);
    }

    @PostMapping("/{id}/cobrar")
    @Idempotente
    public PedidoVista cobrar(@PathVariable Long id, @RequestBody CobrarPedidoRequest request) {
        return service.cobrar(id, request.medio());
    }

    @PostMapping("/{id}/anular-cobro")
    @Idempotente
    public PedidoVista anularCobro(@PathVariable Long id) {
        return service.anularCobro(id);
    }

    @PostMapping("/{id}/cancelar")
    @Idempotente
    public PedidoVista cancelar(@PathVariable Long id) {
        return service.cancelar(id, usuarioId());
    }

    // ---------- opening hours (owner) ----------

    @GetMapping("/configuracion")
    public HorarioPedidos configuracion() {
        return service.horarioPedidos();
    }

    @PutMapping("/configuracion")
    public HorarioPedidos actualizarConfiguracion(@RequestBody HorarioPedidosRequest request) {
        return service.actualizarHorario(request.apertura(), request.cierre());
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
