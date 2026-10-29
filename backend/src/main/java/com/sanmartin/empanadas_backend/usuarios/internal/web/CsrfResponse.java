package com.sanmartin.empanadas_backend.usuarios.internal.web;

import jakarta.validation.constraints.NotNull;

public record CsrfResponse(
        @NotNull String token,
        @NotNull String headerName) { }
