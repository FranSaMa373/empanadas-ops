package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.usuarios.NombresUsuarios;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Serves user names to other modules. Package-private: they only see the {@link NombresUsuarios} contract. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ConsultaNombresUsuarios implements NombresUsuarios {

    private final UsuarioRepository usuarios;

    @Override
    public Map<Long, String> nombresDe(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of(); // nothing to ask: no query
        }
        return usuarios.findAllById(ids).stream().collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
    }
}
