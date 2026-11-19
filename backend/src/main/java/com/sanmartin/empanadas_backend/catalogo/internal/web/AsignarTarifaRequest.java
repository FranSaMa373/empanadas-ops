package com.sanmartin.empanadas_backend.catalogo.internal.web;

import jakarta.validation.constraints.NotNull;

public record AsignarTarifaRequest(@NotNull(message = "Falta la tarifa") Long tarifaId) { }
