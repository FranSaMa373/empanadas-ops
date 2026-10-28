package com.sanmartin.empanadas_backend.usuarios;

import java.util.Optional;

public interface UsuarioActualProvider {
    public Optional<UsuarioActual> actual();
}
