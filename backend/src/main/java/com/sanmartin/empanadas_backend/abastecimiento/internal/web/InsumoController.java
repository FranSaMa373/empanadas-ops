package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.AbastecimientoService;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.EstadoInsumo;
import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/insumos")
@RequiredArgsConstructor
public class InsumoController {

    private final AbastecimientoService service;

    /**
     * GET /api/insumos?estado=ACTIVOS|INACTIVOS|TODOS (default ACTIVOS, what the purchase form needs).
     * An unknown estado is a 400 (Spring cannot convert it), never silently ignored.
     */
    @GetMapping
    public List<InsumoResponse> listar(@RequestParam(required = false) EstadoInsumo estado) {
        return service.listarInsumos(estado).stream().map(InsumoResponse::de).toList();
    }

    /** Rename always; change the unit only while no purchase uses the supply. */
    @PutMapping("/{id}")
    public InsumoResponse actualizar(@PathVariable Long id, @Valid @RequestBody ActualizarInsumoRequest request) {
        return InsumoResponse.de(service.updateInsumo(id, request.nombre(), request.unidadBase(), request.version()));
    }

    /** Soft delete: hidden from the purchase form, history kept. */
    @PostMapping("/{id}/desactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void desactivar(@PathVariable Long id) {
        service.desactivarInsumo(id);
    }

    @PostMapping("/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void reactivar(@PathVariable Long id) {
        service.reactivarInsumo(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public InsumoResponse crear(@Valid @RequestBody CrearInsumoRequest request) {
        return InsumoResponse.de(service.crearInsumo(request.nombre(), request.unidadBase()));
    }
}
