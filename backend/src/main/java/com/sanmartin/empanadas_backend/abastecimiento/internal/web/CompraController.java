package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.AbastecimientoService;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final AbastecimientoService service;
    private final UsuarioActualProvider usuarioActual;

    @GetMapping
    public List<CompraResponse> listar() {
        return service.listarCompras().stream().map(CompraResponse::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompraResponse registrar(@Valid @RequestBody RegistrarCompraRequest request) {
        UsuarioActual usuario = usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));

        var lineas = request.items().stream()
                .map(l -> new RegistrarCompra.Linea(l.insumoId(), l.cantidad(), l.unidad(), l.costoCentavos()))
                .toList();
        var cmd = new RegistrarCompra(request.fecha(), request.proveedor(), OrigenCompra.MANUAL, usuario.id(), lineas);

        return CompraResponse.de(service.registrarCompra(cmd));
    }

    @PostMapping("/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anular(@PathVariable Long id) {
        service.anularCompra(id);
    }
}
