package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.stock.internal.application.ComandosStock;
import com.sanmartin.empanadas_backend.stock.internal.application.ConsultasStock;
import com.sanmartin.empanadas_backend.stock.internal.application.query.MovimientoVista;
import com.sanmartin.empanadas_backend.stock.internal.application.query.OrdenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoMovimiento;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

/**
 * Stock of supplies and empanadas. Commands answer with the item's resulting balance. Only the
 * "Nuevo movimiento" endpoints number their errors ("Línea N:"), see {@link LineasEnErrores}.
 */
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockController {

    private final ComandosStock comandos;
    private final ConsultasStock consultas;
    private final UsuarioActualProvider usuarioActual;

    /**
     * GET /api/stock/saldos?tipo=INSUMO&ids=1,2 — with {@code ids}, exactly one element per id (0 when
     * the item never moved); without them, every item of that type with a balance row.
     */
    @GetMapping("/saldos")
    public List<SaldoItem> saldos(@RequestParam TipoItem tipo, @RequestParam(required = false) Set<Long> ids) {
        return consultas.saldos(tipo, ids);
    }

    /**
     * GET /api/stock/movimientos?tipo=INSUMO&itemId=&movimiento=EGRESO&origen=AJUSTE&orden=cantidad,desc&pagina=&tamanio=
     * Every filter is optional; an unknown {@code movimiento}, {@code origen} or {@code orden} is a
     * 400, never silently ignored. Without {@code orden}: newest first.
     */
    @GetMapping("/movimientos")
    public Pagina<MovimientoVista> movimientos(
            @RequestParam TipoItem tipo,
            @RequestParam(required = false) Long itemId,
            @Parameter(description = "INGRESO or EGRESO") @RequestParam(required = false) TipoMovimiento movimiento,
            @RequestParam(required = false) OrigenMovimiento origen,
            @Parameter(description = "<campo>,<asc|desc>; campo: fecha, tipo, origen, cantidad, saldo",
                    example = "fecha,desc")
            @RequestParam(required = false) String orden,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanio) {
        return consultas.movimientos(tipo, itemId, movimiento, origen, OrdenMovimiento.parse(orden),
                pagina == null ? 0 : pagina,
                tamanio == null ? ConsultasStock.TAMANIO_PAGINA : tamanio);
    }

    /** "Nuevo movimiento" of the supplies tab: every line or none, applied in order. */
    @PostMapping("/insumos/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public List<SaldoItem> registrarInsumos(@Valid @RequestBody MovimientosInsumosRequest request) {
        return LineasEnErrores.numeradas(() -> comandos.registrar(TipoItem.INSUMO,
                request.lineas().stream().map(LineaInsumoRequest::aLinea).toList(), usuarioId()));
    }

    @PostMapping("/insumos/{id}/ingresos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public SaldoItem ingresarInsumo(@PathVariable Long id, @Valid @RequestBody IngresoInsumoRequest request) {
        return LineasEnErrores.sinNumero(() -> comandos.ingresarInsumo(id, request.cantidad(), request.motivo(), usuarioId()));
    }

    @PostMapping("/insumos/{id}/egresos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public SaldoItem egresarInsumo(@PathVariable Long id, @Valid @RequestBody EgresoRequest request) {
        return LineasEnErrores.sinNumero(() -> comandos.egresar(TipoItem.INSUMO, id, request.cantidad(), request.motivo(),
                usuarioId()));
    }

    /** Editing the supply's stock number: the system records the difference as an adjustment (origin AJUSTE). */
    @PutMapping("/insumos/{id}")
    @Idempotente
    public SaldoItem ajustarInsumo(@PathVariable Long id, @Valid @RequestBody AjusteRequest request) {
        return LineasEnErrores.sinNumero(() -> comandos.ajustar(TipoItem.INSUMO, id, request.contado(), request.visto(),
                usuarioId()));
    }

    @PostMapping("/productos/{id}/ingresos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public SaldoItem ingresarProducto(@PathVariable Long id, @Valid @RequestBody IngresoProductoRequest request) {
        return LineasEnErrores.sinNumero(() -> comandos.ingresarProducto(id, request.cantidad(), request.usarInsumos(),
                request.motivo(), usuarioId()));
    }

    /** "Nuevo movimiento" of the products tab: every line or none, applied in order. */
    @PostMapping("/productos/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public List<SaldoItem> registrarProductos(@Valid @RequestBody MovimientosProductosRequest request) {
        return LineasEnErrores.numeradas(() -> comandos.registrar(TipoItem.PRODUCTO,
                request.lineas().stream().map(LineaProductoRequest::aLinea).toList(), usuarioId()));
    }

    @PostMapping("/productos/{id}/egresos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public SaldoItem egresarProducto(@PathVariable Long id, @Valid @RequestBody EgresoRequest request) {
        return LineasEnErrores.sinNumero(() -> comandos.egresar(TipoItem.PRODUCTO, id, request.cantidad(), request.motivo(),
                usuarioId()));
    }

    @PutMapping("/productos/{id}")
    @Idempotente
    public SaldoItem ajustarProducto(@PathVariable Long id, @Valid @RequestBody AjusteRequest request) {
        return LineasEnErrores.sinNumero(() -> comandos.ajustar(TipoItem.PRODUCTO, id, request.contado(), request.visto(),
                usuarioId()));
    }

    private Long usuarioId() {
        return usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"))
                .id();
    }
}
