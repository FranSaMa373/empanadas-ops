package com.sanmartin.empanadas_backend.usuarios.internal.application;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import com.sanmartin.empanadas_backend.usuarios.SesionesRevocadas;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Contrasenia;
import com.sanmartin.empanadas_backend.usuarios.internal.domain.Usuario;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.persistence.UsuarioRepository;
import com.sanmartin.empanadas_backend.usuarios.internal.infrastructure.security.LimiteIntentosLogin;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Own account (S1, S2) and the owner's user management (S4). Every new password passes {@link Contrasenia}
 * (S3) and is stored as BCrypt 12. A change that alters what a session may do (deactivate, role, password)
 * publishes {@link SesionesRevocadas}: after the commit the user's sessions close (all of them, or all but
 * the caller's own when they changed their own password) and so do their live board streams. Under the
 * {@code demo} profile the two published demo accounts cannot be changed at all ({@link ProteccionCuentasDemo}).
 */
@Service
@RequiredArgsConstructor
public class UsuariosService {

    static final String EDICION_CONCURRENTE = "Alguien más lo modificó mientras lo editabas. Recargá y volvé a intentar.";
    static final String EMAIL_DUPLICADO = "Ya existe un usuario con ese email.";

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventos;
    private final LimiteIntentosLogin limite;
    private final ProteccionCuentasDemo proteccion;

    // ---------- own account ----------

    @Transactional
    public Usuario renombrarme(Long yo, String nombre) {
        Usuario u = cargarModificable(yo);
        u.renombrar(nombre);
        return usuarios.saveAndFlush(u);
    }

    /**
     * Checks the current password, sets the new one and closes the user's other sessions. Five wrong current
     * passwords within 15 minutes block the account's attempts until the window ends (checked before BCrypt,
     * like the login; a success does not clear them).
     *
     * @param sesionActual the caller's session id, which stays open (null: none)
     * @throws DemasiadosIntentosException while the account is blocked
     */
    @Transactional
    public void cambiarMiContrasenia(Long yo, String actual, String nueva, String sesionActual) {
        limite.bloqueoCuenta(yo).ifPresent(espera -> {
            throw new DemasiadosIntentosException(espera);
        });
        Usuario u = cargarModificable(yo);
        Contrasenia.validar(nueva);
        if (actual == null || !passwordEncoder.matches(actual, u.getPasswordHash())) {
            limite.registrarFalloCuenta(yo);
            throw new DatoInvalidoException("La contraseña actual no es correcta.");
        }
        u.cambiarContrasenia(passwordEncoder.encode(nueva));
        usuarios.saveAndFlush(u);
        revocar(u, sesionActual);
    }

    // ---------- owner ----------

    /** Active ones first, then by alias. */
    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarios.findAll(Sort.by(Sort.Order.desc("activo"), Sort.Order.asc("nombre"), Sort.Order.asc("id")));
    }

    @Transactional
    public Usuario crear(String email, String nombre, Rol rol, String password) {
        Usuario u = Usuario.crear(email, nombre, rol, null);
        Contrasenia.validar(password);
        if (usuarios.existsByEmail(u.getEmail())) {
            throw new ConflictoException(EMAIL_DUPLICADO);
        }
        u.cambiarContrasenia(passwordEncoder.encode(password));
        try {
            return usuarios.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            // Another request took the email between the check and the flush; the unique index stopped this one.
            throw new ConflictoException(EMAIL_DUPLICADO);
        }
    }

    @Transactional
    public Usuario renombrar(Long id, String nombre, Long version) {
        Usuario u = cargar(id, version);
        u.renombrar(nombre);
        return usuarios.saveAndFlush(u);
    }

    /** Any role change closes the user's sessions: they hold the old role. */
    @Transactional
    public Usuario cambiarRol(Long id, Rol rol, Long version) {
        long duenios = usuarios.bloquearDueniosActivos().size();
        Usuario u = cargar(id, version);
        if (u.cambiarRol(rol, duenios)) {
            usuarios.saveAndFlush(u);
            revocar(u, null);
        }
        return u;
    }

    /** Already inactive: nothing to do, same answer (the command is idempotent, S4). */
    @Transactional
    public Usuario desactivar(Long id, Long yo) {
        long duenios = usuarios.bloquearDueniosActivos().size();
        Usuario u = cargarModificable(id);
        if (u.desactivar(yo, duenios)) {
            usuarios.saveAndFlush(u);
            revocar(u, null);
        }
        return u;
    }

    @Transactional
    public Usuario reactivar(Long id) {
        Usuario u = cargar(id);
        if (u.reactivar()) {
            usuarios.saveAndFlush(u);
        }
        return u;
    }

    /**
     * A new password for someone else; closes their sessions.
     *
     * @param sesionActual kept open when the owner resets their own password (null: none)
     */
    @Transactional
    public Usuario ponerContrasenia(Long id, String password, Long version, String sesionActual) {
        Usuario u = cargar(id, version);
        Contrasenia.validar(password);
        u.cambiarContrasenia(passwordEncoder.encode(password));
        usuarios.saveAndFlush(u);
        revocar(u, sesionActual);
        return u;
    }

    private void revocar(Usuario u, String salvoSesion) {
        eventos.publishEvent(new SesionesRevocadas(u.getEmail(), salvoSesion));
    }

    private Usuario cargar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new NoEncontradoException("No existe el usuario."));
    }

    /** A user the demo profile lets change (S4): a demo account is 409 there. */
    private Usuario cargarModificable(Long id) {
        Usuario u = cargar(id);
        proteccion.exigirModificable(u);
        return u;
    }

    /** Modifiable and still in the version the caller saw. */
    private Usuario cargar(Long id, Long version) {
        Usuario u = cargarModificable(id);
        if (version == null || u.getVersion() != version) {
            throw new ConflictoException(EDICION_CONCURRENTE);
        }
        return u;
    }
}
