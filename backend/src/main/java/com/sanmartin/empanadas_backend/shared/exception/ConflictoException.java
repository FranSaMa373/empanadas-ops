package com.sanmartin.empanadas_backend.shared.exception;

import lombok.experimental.StandardException;

/** The operation conflicts with the current state (duplicate, already done). Mapped to 409. Plain Java so domain code does not depend on Spring web. */
@StandardException
public class ConflictoException extends RuntimeException { }
