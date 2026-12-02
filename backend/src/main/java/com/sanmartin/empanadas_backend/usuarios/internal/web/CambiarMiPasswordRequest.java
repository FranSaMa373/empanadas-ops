package com.sanmartin.empanadas_backend.usuarios.internal.web;

import jakarta.validation.constraints.NotNull;

/** The current password and the new one (S3 rule). */
public record CambiarMiPasswordRequest(@NotNull String actual, @NotNull String nueva) { }
