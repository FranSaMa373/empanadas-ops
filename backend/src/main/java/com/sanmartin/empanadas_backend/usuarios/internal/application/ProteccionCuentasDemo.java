package com.sanmartin.empanadas_backend.usuarios.internal.application;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.usuarios.CuentasDemo;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * S4: under the {@code demo} profile the two published accounts cannot be deactivated, re-roled, renamed or
 * given another password, by anyone (themselves included), so every visitor finds them as published. Other
 * accounts, including those a visitor creates, stay manageable. Without the profile it never refuses.
 */
@Component
class ProteccionCuentasDemo {

    static final String PERFIL = "demo";
    static final String MENSAJE = "Las cuentas de demostración no se pueden modificar.";
    private static final Set<String> PROTEGIDAS = Set.of(CuentasDemo.EMAIL_DUENIO, CuentasDemo.EMAIL_EMPLEADO);

    private final boolean activa;

    ProteccionCuentasDemo(Environment environment) {
        this.activa = environment.acceptsProfiles(Profiles.of(PERFIL));
    }

    /** @throws ConflictoException (409) for a demo account under the demo profile */
    void exigirModificable(Usuario usuario) {
        if (activa && PROTEGIDAS.contains(usuario.getEmail())) {
            throw new ConflictoException(MENSAJE);
        }
    }
}
