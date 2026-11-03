package com.sanmartin.empanadas_backend.shared;

/** Input that breaks a business rule. Mapped to 400. Plain Java so domain code does not depend on Spring web. */
public class DatoInvalidoException extends RuntimeException {
    public DatoInvalidoException(String message) {
        super(message);
    }
}
