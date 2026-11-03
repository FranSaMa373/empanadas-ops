package com.sanmartin.empanadas_backend.shared;

/** The operation conflicts with the current state (duplicate, already done). Mapped to 409. Plain Java so domain code does not depend on Spring web. */
public class ConflictoException extends RuntimeException {
    public ConflictoException(String message) {
        super(message);
    }
}
