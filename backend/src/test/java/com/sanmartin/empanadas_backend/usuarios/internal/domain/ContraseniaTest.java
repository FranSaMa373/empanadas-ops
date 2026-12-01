package com.sanmartin.empanadas_backend.usuarios.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S3: at least 10 characters, at least 3 digits, no whitespace; the message names what is missing. */
class ContraseniaTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "abcdef123      | La contraseña necesita al menos 10 caracteres.",
            "abcdefgh12     | La contraseña necesita al menos 3 números.",
            "'abcd efg123'  | La contraseña no puede tener espacios.",
            "'abcdefg12\t3' | La contraseña no puede tener espacios.",
            "abc12          | La contraseña necesita al menos 10 caracteres y 3 números.",
            "'a b123'       | La contraseña necesita al menos 10 caracteres y ningún espacio.",
            "'abcd efgh12'  | La contraseña necesita al menos 3 números y ningún espacio.",
            "'ab 1'         | La contraseña necesita al menos 10 caracteres, 3 números y ningún espacio.",
            "''             | La contraseña necesita al menos 10 caracteres y 3 números."})
    void rechaza_nombrando_lo_que_falta(String clave, String mensaje) {
        assertThatThrownBy(() -> Contrasenia.validar(clave))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage(mensaje);
    }

    @Test
    void sin_contrasenia_es_lo_mismo_que_vacia() {
        assertThatThrownBy(() -> Contrasenia.validar(null))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La contraseña necesita al menos 10 caracteres y 3 números.");
    }

    @Test
    void un_espacio_no_separable_tambien_es_un_espacio() {
        assertThatThrownBy(() -> Contrasenia.validar("abcdefg 123"))
                .hasMessage("La contraseña no puede tener espacios.");
    }

    @ParameterizedTest
    @CsvSource({"abcdefg123", "1234567890", "ñandú-12345", "Ab1!Cd2?Ef3"})
    void acepta_10_caracteres_con_3_numeros(String clave) {
        assertThatCode(() -> Contrasenia.validar(clave)).doesNotThrowAnyException();
    }

    @Test
    void bcrypt_no_mira_mas_alla_de_72_bytes_asi_que_no_se_aceptan() {
        assertThatCode(() -> Contrasenia.validar("a".repeat(69) + "123")).doesNotThrowAnyException();
        assertThatThrownBy(() -> Contrasenia.validar("a".repeat(70) + "123"))
                .isInstanceOf(DatoInvalidoException.class)
                .hasMessage("La contraseña puede tener como mucho 72 caracteres.");
    }
}
