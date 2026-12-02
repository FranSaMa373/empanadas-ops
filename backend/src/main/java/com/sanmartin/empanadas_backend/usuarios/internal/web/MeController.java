package com.sanmartin.empanadas_backend.usuarios.internal.web;

import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import com.sanmartin.empanadas_backend.usuarios.internal.application.DemasiadosIntentosException;
import com.sanmartin.empanadas_backend.usuarios.internal.application.UsuariosService;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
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

    /**
     * 204; this session stays (with a new id, against fixation), the user's other sessions are closed. A wrong
     * current password is 400; after five of them in 15 minutes, 429 with {@code Retry-After}.
     */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarPassword(@Valid @RequestBody CambiarMiPasswordRequest request, HttpServletRequest http) {
        service.cambiarMiContrasenia(actual().id(), request.actual(), request.nueva(), sesion(http));
        if (http.getSession(false) != null) {
            http.changeSessionId();
        }
    }

    @ExceptionHandler(DemasiadosIntentosException.class)
    ResponseEntity<ProblemDetail> demasiadosIntentos(DemasiadosIntentosException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problem.setTitle("Demasiados intentos");
        long segundos = Math.max(1, (ex.espera().toMillis() + 999) / 1000);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(segundos))
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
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
