package com.sanmartin.empanadas_backend.finanzas.internal.application.query;

import jakarta.validation.constraints.NotNull;

/** @param diasAbiertos days the shop opens a week (1–7; 6 until the owner sets it) */
public record ConfiguracionFinanzas(@NotNull Integer diasAbiertos) { }
