package com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security;

import com.sanmartin.empanadas_backend.usuarios.UsuarioActual;
import com.sanmartin.empanadas_backend.usuarios.UsuarioActualProvider;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UsuarioActualProviderImpl implements UsuarioActualProvider {

    private final UsuarioRepository usuarios;

    @Override
    public Optional<UsuarioActual> actual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }

        return usuarios.findByEmail(auth.getName())
                .map(u -> new UsuarioActual(u.getId(), u.getNombre(), u.getEmail(), u.getRol()));
    }
}
