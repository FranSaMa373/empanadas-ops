package com.sanmartin.empanadas_backend.shared.exception;

import lombok.experimental.StandardException;

/** The request is well formed but cannot be processed as sent (a reused idempotency key). Mapped to 422. */
@StandardException
public class PedidoNoProcesableException extends RuntimeException { }
