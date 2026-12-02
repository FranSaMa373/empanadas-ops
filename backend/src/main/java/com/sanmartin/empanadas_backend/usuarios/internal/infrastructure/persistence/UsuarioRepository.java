package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * The active owners, locked ({@code FOR UPDATE}): two owners demoting or deactivating each other at once
     * take turns, and the second one counts again after the first one committed. Locked in id order, so two
     * of them never wait for each other's rows (deadlock).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.rol = com.sanmartin.empanadas_backend.usuarios.Rol.DUENIO and u.activo = true order by u.id")
    List<Usuario> bloquearDueniosActivos();
}
