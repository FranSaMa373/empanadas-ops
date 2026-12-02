package com.sanmartin.empanadas_backend.usuarios.internal.web;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import jakarta.validation.constraints.NotNull;

/** The email is normalized (trimmed, lower case); the password follows the S3 rule. */
public record CrearUsuarioRequest(
        @NotNull String email,
        @NotNull String nombre,
        @NotNull Rol rol,
        @NotNull String password) { }
