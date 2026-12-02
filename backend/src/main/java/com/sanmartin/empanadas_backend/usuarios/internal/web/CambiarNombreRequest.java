package com.sanmartin.empanadas_backend.usuarios.internal.web;

import jakarta.validation.constraints.NotNull;

public record CambiarNombreRequest(@NotNull String nombre, @NotNull Long version) { }
