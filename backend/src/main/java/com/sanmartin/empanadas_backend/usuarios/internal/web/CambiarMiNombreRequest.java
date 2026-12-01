package com.sanmartin.empanadas_backend.usuarios.internal.web;

import jakarta.validation.constraints.NotNull;

/** The alias (trimmed, 1 to 60 characters). */
public record CambiarMiNombreRequest(@NotNull String nombre) { }
