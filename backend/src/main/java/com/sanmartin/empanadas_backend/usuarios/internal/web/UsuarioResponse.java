package com.sanmartin.empanadas_backend.usuarios.internal.web;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import jakarta.validation.constraints.NotNull;

/** A user as the owner sees it. Never the password hash. */
public record UsuarioResponse(
        @NotNull Long id,
        @NotNull String email,
        @NotNull String nombre,
        @NotNull Rol rol,
        @NotNull Boolean activo,
        @NotNull Long version) {

    static UsuarioResponse de(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getEmail(), u.getNombre(), u.getRol(), u.isActivo(), u.getVersion());
    }
}
