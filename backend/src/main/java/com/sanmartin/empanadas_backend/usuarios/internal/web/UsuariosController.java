package com.sanmartin.empanadas_backend.usuarios.internal.web;

import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import com.sanmartin.empanadas_backend.usuarios.internal.application.UsuariosService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * The owner's user management (S4); {@code /api/usuarios/**} is DUENIO only (SecurityConfig). Edits carry
 * the version they saw (409 when someone else changed it). Deactivating, changing the role or setting a new
 * password closes that user's sessions and live board streams.
 */
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuariosController {

    private final UsuariosService service;
    private final UsuarioActualProvider usuarioActual;

    /** Active ones first, then by alias. */
    @GetMapping
    public List<UsuarioResponse> listar() {
        return service.listar().stream().map(UsuarioResponse::de).toList();
    }

    /** 409 when the email (normalized) is taken. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public UsuarioResponse crear(@Valid @RequestBody CrearUsuarioRequest request) {
        return UsuarioResponse.de(service.crear(request.email(), request.nombre(), request.rol(), request.password()));
    }

    @PutMapping("/{id}/nombre")
    public UsuarioResponse renombrar(@PathVariable Long id, @Valid @RequestBody CambiarNombreRequest request) {
        return UsuarioResponse.de(service.renombrar(id, request.nombre(), request.version()));
    }

    /** 409 when it would leave no active owner. */
    @PutMapping("/{id}/rol")
    public UsuarioResponse cambiarRol(@PathVariable Long id, @Valid @RequestBody CambiarRolRequest request) {
        return UsuarioResponse.de(service.cambiarRol(id, request.rol(), request.version()));
    }

    /** 409 for yourself or the last active owner; an inactive one stays as it is. */
    @PostMapping("/{id}/desactivar")
    @Idempotente
    public UsuarioResponse desactivar(@PathVariable Long id) {
        return UsuarioResponse.de(service.desactivar(id, actual().id()));
    }

    @PostMapping("/{id}/reactivar")
    @Idempotente
    public UsuarioResponse reactivar(@PathVariable Long id) {
        return UsuarioResponse.de(service.reactivar(id));
    }

    /** A new password for that user (S3 rule). */
    @PutMapping("/{id}/password")
    public UsuarioResponse ponerPassword(@PathVariable Long id, @Valid @RequestBody PonerPasswordRequest request,
                                         HttpServletRequest http) {
        return UsuarioResponse.de(service.ponerContrasenia(id, request.password(), request.version(),
                MeController.sesion(http)));
    }

    private UsuarioActual actual() {
        return usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));
    }
}
