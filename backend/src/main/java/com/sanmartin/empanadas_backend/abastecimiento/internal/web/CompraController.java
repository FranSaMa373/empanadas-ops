package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.AbastecimientoService;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.command.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final AbastecimientoService service;
    private final UsuarioActualProvider usuarioActual;

    @GetMapping
    public List<CompraResponse> listar() {
        List<Compra> todas = service.listarCompras();
        // Reverse link (original -> its correction) so the screen can show "corregida".
        Map<Long, Long> reemplazadaPor = todas.stream()
                .filter(c -> c.getReemplazaA() != null)
                .collect(Collectors.toMap(Compra::getReemplazaA, Compra::getId));
        return todas.stream().map(c -> CompraResponse.de(c, reemplazadaPor.get(c.getId()))).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompraResponse registrar(@Valid @RequestBody RegistrarCompraRequest request) {
        return CompraResponse.de(service.registrarCompra(aComando(request)), null);
    }

    @PostMapping("/{id}/corregir")
    @ResponseStatus(HttpStatus.CREATED)
    public CompraResponse corregir(@PathVariable Long id, @Valid @RequestBody RegistrarCompraRequest request) {
        return CompraResponse.de(service.corregirCompra(id, aComando(request)), null);
    }

    @PostMapping("/{id}/anular")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anular(@PathVariable Long id) {
        service.anularCompra(id);
    }

    private RegistrarCompra aComando(RegistrarCompraRequest request) {
        UsuarioActual usuario = usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));
        var lineas = request.items().stream()
                .map(l -> new RegistrarCompra.Linea(l.insumoId(), l.cantidad(), l.unidad(), l.costoCentavos()))
                .toList();
        return new RegistrarCompra(request.fecha(), request.proveedor(), OrigenCompra.MANUAL, usuario.id(), lineas);
    }
}
