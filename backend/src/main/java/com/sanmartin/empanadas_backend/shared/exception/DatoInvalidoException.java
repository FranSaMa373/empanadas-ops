package com.sanmartin.empanadas_backend.shared.exception;

import lombok.experimental.StandardException;

/** Input that breaks a business rule. Mapped to 400. Plain Java so domain code does not depend on Spring web. */
@StandardException
public class DatoInvalidoException extends RuntimeException { }
