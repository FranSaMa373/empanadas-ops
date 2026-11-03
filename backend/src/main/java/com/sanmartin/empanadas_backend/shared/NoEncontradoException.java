package com.sanmartin.empanadas_backend.shared;

/** The requested resource does not exist. Mapped to 404. Plain Java so domain code does not depend on Spring web. */
public class NoEncontradoException extends RuntimeException {
    public NoEncontradoException(String message) {
        super(message);
    }
}
