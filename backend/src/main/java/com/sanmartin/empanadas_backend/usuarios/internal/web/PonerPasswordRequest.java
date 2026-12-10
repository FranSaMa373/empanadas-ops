package com.sanmartin.empanadas_backend.usuarios.internal.web;

import jakarta.validation.constraints.NotNull;

public record PonerPasswordRequest(@NotNull String password, @NotNull Long version) { }
