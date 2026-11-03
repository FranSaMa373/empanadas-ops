package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.AbastecimientoService;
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

    @GetMapping
    public List<InsumoResponse> listar() {
        return service.listarInsumos().stream().map(InsumoResponse::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InsumoResponse crear(@Valid @RequestBody CrearInsumoRequest request) {
        return InsumoResponse.de(service.crearInsumo(request.nombre(), request.unidadBase()));
    }
}
