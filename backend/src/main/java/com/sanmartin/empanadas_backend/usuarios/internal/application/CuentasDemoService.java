package com.sanmartin.empanadas_backend.usuarios.internal.application;

import com.sanmartin.empanadas_backend.usuarios.CuentasDemo;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** {@link CuentasDemo} under the {@code demo} profile: "Dueño Demo" (DUENIO) and "Empleado Demo" (EMPLEADO). */
@Service
@Profile(ProteccionCuentasDemo.PERFIL)
@RequiredArgsConstructor
class CuentasDemoService implements CuentasDemo {

    private static final Logger log = LoggerFactory.getLogger(CuentasDemoService.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public Ids asegurar() {
        return new Ids(asegurar(EMAIL_DUENIO, "Dueño Demo", Rol.DUENIO),
                asegurar(EMAIL_EMPLEADO, "Empleado Demo", Rol.EMPLEADO));
    }

    private long asegurar(String email, String alias, Rol rol) {
        return usuarios.findByEmail(email).map(Usuario::getId).orElseGet(() -> {
            Usuario u = Usuario.crear(email, alias, rol, passwordEncoder.encode(PASSWORD));
            long id = usuarios.saveAndFlush(u).getId();
            log.info("Creado el usuario demo {}", email);
            return id;
        });
    }
}
