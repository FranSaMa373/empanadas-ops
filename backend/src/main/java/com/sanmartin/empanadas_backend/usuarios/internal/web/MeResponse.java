package com.sanmartin.empanadas_backend.usuarios.internal.web;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import jakarta.validation.constraints.NotNull;

public record MeResponse(
        @NotNull Long id,
        @NotNull String nombre,
        @NotNull String email,
        @NotNull Rol rol) { }
