package com.sanmartin.empanadas_backend.usuarios.internal.web;

import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import com.sanmartin.empanadas_backend.usuarios.internal.application.UsuariosService;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The logged-in user's own account (S1, S2): any role. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class MeController {

    private final UsuarioActualProvider usuarioActual;
    private final UsuariosService service;

    @GetMapping
    public MeResponse me() {
        UsuarioActual usuario = actual();
        return new MeResponse(usuario.id(), usuario.nombre(), usuario.email(), usuario.rol());
    }

    /** The alias shown in the shell. */
    @PutMapping("/nombre")
    public MeResponse cambiarNombre(@Valid @RequestBody CambiarMiNombreRequest request) {
        Usuario u = service.renombrarme(actual().id(), request.nombre());
        return new MeResponse(u.getId(), u.getNombre(), u.getEmail(), u.getRol());
    }

    /** 204; this session stays, the user's other sessions are closed. A wrong current password is 400. */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarPassword(@Valid @RequestBody CambiarMiPasswordRequest request, HttpServletRequest http) {
        service.cambiarMiContrasenia(actual().id(), request.actual(), request.nueva(), sesion(http));
    }

    private UsuarioActual actual() {
        return usuarioActual.actual()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión inválida"));
    }

    static String sesion(HttpServletRequest http) {
        HttpSession sesion = http.getSession(false);
        return sesion == null ? null : sesion.getId();
    }
}
