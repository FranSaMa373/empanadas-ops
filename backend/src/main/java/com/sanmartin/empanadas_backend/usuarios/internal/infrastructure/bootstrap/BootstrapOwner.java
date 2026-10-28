package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.bootstrap;

import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Email;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class BootstrapOwner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapOwner.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public BootstrapOwner(UsuarioRepository usuarios,
                          PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap.owner-email:}") String email,
                          @Value("${app.bootstrap.owner-password:}") String password) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.email = Email.normalizar(email);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) {
            return;
        }
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("No hay usuarios y faltan BOOTSTRAP_OWNER_EMAIL / BOOTSTRAP_OWNER_PASSWORD");
            return;
        }

        Usuario duenio = new Usuario();
        duenio.setNombre("Dueño");
        duenio.setEmail(email);
        duenio.setPasswordHash(passwordEncoder.encode(password));
        duenio.setRol(Rol.DUENIO);

        usuarios.save(duenio);
        log.info("Creado el usuario dueño {}", email);
    }
}