package com.sanmartin.empanadas_backend.usuarios.internal.web;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import jakarta.validation.constraints.NotNull;

public record CambiarRolRequest(@NotNull Rol rol, @NotNull Long version) { }
