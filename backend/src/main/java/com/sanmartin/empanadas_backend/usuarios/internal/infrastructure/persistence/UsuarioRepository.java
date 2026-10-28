package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    Optional<Usuario> findByGoogleSub(String googleSub);
}
