package com.sanmartin.empanadas_backend.usuarios.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * A person who logs into the panel. The email is the unique login; {@code nombre} is the alias shown in the
 * shell (S1). The owner-management guards (S4) live here: nobody deactivates themselves and the system never
 * runs out of active owners. The caller passes the number of active owners it counted under a lock.
 */
@Getter @Setter
@Entity
@Table(name = "usuario")
public class Usuario extends Auditable {

    static final int ALIAS_MAXIMO = 60;
    static final String ULTIMO_DUENIO = "Tiene que quedar al menos un dueño activo.";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rol rol;

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private long version;

    /** A new active user; the password hash comes from an already validated password ({@link Contrasenia}). */
    public static Usuario crear(String email, String nombre, Rol rol, String passwordHash) {
        Usuario u = new Usuario();
        u.email = Email.validar(email);
        u.renombrar(nombre);
        if (rol == null) {
            throw new DatoInvalidoException("Falta el rol.");
        }
        u.rol = rol;
        u.passwordHash = passwordHash;
        return u;
    }

    /** The alias, trimmed, 1 to 60 characters. */
    public void renombrar(String alias) {
        String limpio = alias == null ? "" : alias.strip();
        int largo = limpio.codePointCount(0, limpio.length());
        if (largo < 1 || largo > ALIAS_MAXIMO) {
            throw new DatoInvalidoException("El alias necesita entre 1 y " + ALIAS_MAXIMO + " caracteres.");
        }
        this.nombre = limpio;
    }

    public void cambiarContrasenia(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /**
     * @param actorId         who asks (never themselves)
     * @param dueniosActivos  active owners now, this one included
     * @return false when it already was inactive
     */
    public boolean desactivar(Long actorId, long dueniosActivos) {
        if (id != null && id.equals(actorId)) {
            throw new ConflictoException("No podés desactivarte a vos mismo.");
        }
        if (!activo) {
            return false;
        }
        exigirOtroDuenio(dueniosActivos);
        activo = false;
        return true;
    }

    /** @return false when it already was active */
    public boolean reactivar() {
        if (activo) {
            return false;
        }
        activo = true;
        return true;
    }

    /**
     * @param dueniosActivos active owners now, this one included
     * @return false when it already had that role
     */
    public boolean cambiarRol(Rol nuevo, long dueniosActivos) {
        if (nuevo == null) {
            throw new DatoInvalidoException("Falta el rol.");
        }
        if (nuevo == rol) {
            return false;
        }
        if (activo) {
            exigirOtroDuenio(dueniosActivos);
        }
        rol = nuevo;
        return true;
    }

    /** This one stops being an active owner: another one has to remain. */
    private void exigirOtroDuenio(long dueniosActivos) {
        if (rol == Rol.DUENIO && dueniosActivos <= 1) {
            throw new ConflictoException(ULTIMO_DUENIO);
        }
    }
}
