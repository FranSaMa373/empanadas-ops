package com.sanmartin.empanadas_backend.finanzas.internal.web;

import jakarta.validation.constraints.NotNull;

/** @param diasAbiertos 1 to 7 */
public record ConfiguracionFinanzasRequest(@NotNull(message = "Faltan los días abiertos") Integer diasAbiertos) { }
