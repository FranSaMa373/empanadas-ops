package com.sanmartin.empanadas_backend.usuarios.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.usuarios.Rol;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S1 alias and S4 guards, on the aggregate. */
class UsuarioTest {

    static final String ULTIMO = "Tiene que quedar al menos un dueño activo.";

    private static Usuario usuario(long id, Rol rol) {
        Usuario u = Usuario.crear("  Alguien@Test.COM ", " Alguien ", rol, "hash");
        u.setId(id);
        return u;
    }

    @Test
    void se_crea_activo_con_email_normalizado_y_alias_recortado() {
        Usuario u = usuario(1, Rol.EMPLEADO);

        assertThat(u.getEmail()).isEqualTo("alguien@test.com");
        assertThat(u.getNombre()).isEqualTo("Alguien");
        assertThat(u.isActivo()).isTrue();
    }

    @Test
    void el_alias_va_de_1_a_60_caracteres_recortado() {
        Usuario u = usuario(1, Rol.EMPLEADO);

        assertThatThrownBy(() -> u.renombrar("   ")).isInstanceOf(DatoInvalidoException.class)
                .hasMessage("El alias necesita entre 1 y 60 caracteres.");
        assertThatThrownBy(() -> u.renombrar(null)).hasMessage("El alias necesita entre 1 y 60 caracteres.");
        assertThatThrownBy(() -> u.renombrar("x".repeat(61))).hasMessage("El alias necesita entre 1 y 60 caracteres.");
        assertThat(u.getNombre()).isEqualTo("Alguien");

        u.renombrar("  " + "y".repeat(60) + " ");
        assertThat(u.getNombre()).isEqualTo("y".repeat(60));
    }

    @Test
    void el_email_tiene_que_parecer_un_email() {
        assertThatThrownBy(() -> Usuario.crear("sin-arroba", "X", Rol.EMPLEADO, "h"))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("El email no es válido.");
        assertThatThrownBy(() -> Usuario.crear(" ", "X", Rol.EMPLEADO, "h")).hasMessage("El email no es válido.");
        assertThatThrownBy(() -> Usuario.crear("a b@c.com", "X", Rol.EMPLEADO, "h")).hasMessage("El email no es válido.");
    }

    @Test
    void nadie_se_desactiva_a_si_mismo() {
        Usuario u = usuario(7, Rol.DUENIO);

        assertThatThrownBy(() -> u.desactivar(7L, 3)).isInstanceOf(ConflictoException.class)
                .hasMessage("No podés desactivarte a vos mismo.");
        assertThat(u.isActivo()).isTrue();
    }

    @Test
    void no_se_desactiva_al_ultimo_duenio_activo() {
        Usuario u = usuario(7, Rol.DUENIO);

        assertThatThrownBy(() -> u.desactivar(8L, 1)).isInstanceOf(ConflictoException.class).hasMessage(ULTIMO);
        assertThat(u.isActivo()).isTrue();

        assertThat(u.desactivar(8L, 2)).isTrue();
        assertThat(u.isActivo()).isFalse();
        // Already inactive: nothing to do, whatever the count.
        assertThat(u.desactivar(8L, 0)).isFalse();
    }

    @Test
    void desactivar_un_empleado_no_mira_los_duenios() {
        Usuario u = usuario(7, Rol.EMPLEADO);

        assertThat(u.desactivar(8L, 1)).isTrue();
        assertThat(u.reactivar()).isTrue();
        assertThat(u.reactivar()).isFalse();
        assertThat(u.isActivo()).isTrue();
    }

    @Test
    void no_se_degrada_al_ultimo_duenio_activo() {
        Usuario u = usuario(7, Rol.DUENIO);

        assertThatThrownBy(() -> u.cambiarRol(Rol.EMPLEADO, 1)).isInstanceOf(ConflictoException.class).hasMessage(ULTIMO);
        assertThat(u.getRol()).isEqualTo(Rol.DUENIO);

        assertThat(u.cambiarRol(Rol.DUENIO, 1)).isFalse();
        assertThat(u.cambiarRol(Rol.EMPLEADO, 2)).isTrue();
        assertThat(u.getRol()).isEqualTo(Rol.EMPLEADO);
        assertThat(u.cambiarRol(Rol.DUENIO, 0)).isTrue();
    }

    @Test
    void un_duenio_inactivo_se_puede_degradar_aunque_sea_el_unico_duenio() {
        Usuario u = usuario(7, Rol.DUENIO);
        u.desactivar(8L, 2);

        assertThat(u.cambiarRol(Rol.EMPLEADO, 1)).isTrue();
    }
}
