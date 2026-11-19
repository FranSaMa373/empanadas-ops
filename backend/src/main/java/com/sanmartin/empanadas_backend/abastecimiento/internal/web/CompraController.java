package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.AbastecimientoService;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.command.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraDetalle;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraResumen;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.EstadoCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.FiltrosCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.OrdenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final AbastecimientoService service;
    private final UsuarioActualProvider usuarioActual;

    /**
     * GET /api/compras?texto=queso&estado=ANULADAS&desde=2026-11-01&hasta=2026-11-30&orden=total,desc&pagina=1&tamanio=20
     * Every parameter is optional. An unknown {@code estado}, a malformed date or an unknown
     * {@code orden} is a 400, never silently ignored. Without {@code orden}: newest first.
     */
    @GetMapping
    public Pagina<CompraResumen> listar(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) EstadoCompra estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @Parameter(description = "<campo>,<asc|desc>; campo: fecha, codigo, proveedor, total",
                    example = "fecha,desc")
            @RequestParam(required = false) String orden,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanio) {
        return service.listCompras(new FiltrosCompra(texto, estado, desde, hasta), OrdenCompra.parse(orden),
                pagina == null ? 0 : pagina,
                tamanio == null ? AbastecimientoService.TAMANIO_PAGINA : tamanio);
    }

    @GetMapping("/{id}")
    public CompraDetalle detalle(@PathVariable Long id) {
        return service.getCompra(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public CompraDetalle registrar(@Valid @RequestBody RegistrarCompraRequest request) {
        return service.registrarCompra(aComando(request));
    }

    /** Edits a purchase: for the user it is the same purchase (same code); the data keeps the history. */
    @PostMapping("/{id}/corregir")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public CompraDetalle corregir(@PathVariable Long id, @Valid @RequestBody RegistrarCompraRequest request) {
        return service.corregirCompra(id, aComando(request));
    }

    @PostMapping("/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void anular(@PathVariable Long id) {
        service.anularCompra(id, usuario().id());
    }

    private RegistrarCompra aComando(RegistrarCompraRequest request) {
        UsuarioActual usuario = usuario();
        var lineas = request.items().stream()
                .map(l -> new RegistrarCompra.Linea(l.insumoId(), l.cantidad(), l.unidad(), l.costoCentavos()))
                .toList();
        return new RegistrarCompra(request.fecha(), request.proveedor(), OrigenCompra.MANUAL, usuario.id(), lineas);
    }

    private UsuarioActual usuario() {
        return usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));
    }
}
