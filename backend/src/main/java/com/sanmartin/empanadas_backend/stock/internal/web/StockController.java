package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.stock.internal.application.StockService;
import com.sanmartin.empanadas_backend.stock.internal.application.query.MovimientoVista;
import com.sanmartin.empanadas_backend.stock.internal.application.query.SaldoItem;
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

/** Stock of supplies and empanadas. Commands answer with the item's resulting balance. */
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockService service;
    private final UsuarioActualProvider usuarioActual;

    /**
     * GET /api/stock/saldos?tipo=INSUMO&ids=1,2 — without {@code ids}, every item of that type with
     * a balance. An item absent from the answer has 0.
     */
    @GetMapping("/saldos")
    public List<SaldoItem> saldos(@RequestParam TipoItem tipo, @RequestParam(required = false) Set<Long> ids) {
        return service.saldos(tipo, ids);
    }

    /** GET /api/stock/movimientos?tipo=INSUMO&itemId=&movimiento=EGRESO&pagina=&tamanio= — newest first. */
    @GetMapping("/movimientos")
    public Pagina<MovimientoVista> movimientos(
            @RequestParam TipoItem tipo,
            @RequestParam(required = false) Long itemId,
            @Parameter(description = "INGRESO, EGRESO or AJUSTE") @RequestParam(required = false) TipoMovimiento movimiento,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanio) {
        return service.movimientos(tipo, itemId, movimiento,
                pagina == null ? 0 : pagina,
                tamanio == null ? StockService.TAMANIO_PAGINA : tamanio);
    }

    @PostMapping("/insumos/{id}/egresos")
    @ResponseStatus(HttpStatus.CREATED)
    public SaldoItem egresarInsumo(@PathVariable Long id, @Valid @RequestBody EgresoRequest request) {
        return service.egresar(TipoItem.INSUMO, id, request.cantidad(), request.motivo(), usuarioId());
    }

    /** Editing the supply's stock number: the system records the difference as an adjustment. */
    @PutMapping("/insumos/{id}")
    public SaldoItem ajustarInsumo(@PathVariable Long id, @Valid @RequestBody AjusteRequest request) {
        return service.ajustar(TipoItem.INSUMO, id, request.contado(), request.visto(), usuarioId());
    }

    @PostMapping("/productos/{id}/ingresos")
    @ResponseStatus(HttpStatus.CREATED)
    public SaldoItem ingresarProducto(@PathVariable Long id, @Valid @RequestBody IngresoProductoRequest request) {
        return service.ingresarProducto(id, request.cantidad(), request.usarInsumos(), usuarioId());
    }

    @PostMapping("/productos/{id}/egresos")
    @ResponseStatus(HttpStatus.CREATED)
    public SaldoItem egresarProducto(@PathVariable Long id, @Valid @RequestBody EgresoRequest request) {
        return service.egresar(TipoItem.PRODUCTO, id, request.cantidad(), request.motivo(), usuarioId());
    }

    @PutMapping("/productos/{id}")
    public SaldoItem ajustarProducto(@PathVariable Long id, @Valid @RequestBody AjusteRequest request) {
        return service.ajustar(TipoItem.PRODUCTO, id, request.contado(), request.visto(), usuarioId());
    }

    private Long usuarioId() {
        return usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"))
                .id();
    }
}
