package com.sanmartin.empanadas_backend.usuarios.internal.application;

import java.time.Duration;

/** Too many wrong current passwords for this account: try again after {@link #espera()}. Mapped to 429. */
public class DemasiadosIntentosException extends RuntimeException {

    private final Duration espera;

    public DemasiadosIntentosException(Duration espera) {
        super("Demasiados intentos con la contraseña actual. Esperá unos minutos y volvé a intentar.");
        this.espera = espera;
    }

    public Duration espera() {
        return espera;
    }
}
