package com.sanmartin.empanadas_backend.shared.exception;

import lombok.experimental.StandardException;

/** The requested resource does not exist. Mapped to 404. Plain Java so domain code does not depend on Spring web. */
@StandardException
public class NoEncontradoException extends RuntimeException { }
