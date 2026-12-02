package com.sanmartin.empanadas_backend.usuarios.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The password rule (S3), in one place: at least {@value #MINIMO} characters, at least {@value #NUMEROS}
 * digits and no whitespace (Unicode spaces and the zero-width characters included). It applies to every new password (own change, owner reset, new user); the
 * bootstrap owner's is not checked. The message names everything that is missing at once.
 */
public final class Contrasenia {

    static final int MINIMO = 10;
    static final int NUMEROS = 3;
    /** BCrypt only reads the first 72 bytes (and Spring's encoder refuses longer ones). */
    static final int MAXIMO_BYTES = 72;

    private Contrasenia() {
    }

    /** @throws DatoInvalidoException naming what is missing; null counts as empty */
    public static void validar(String clave) {
        String texto = clave == null ? "" : clave;
        boolean corta = texto.codePointCount(0, texto.length()) < MINIMO;
        boolean pocosNumeros = texto.chars().filter(c -> c >= '0' && c <= '9').count() < NUMEROS;
        boolean espacios = texto.codePoints().anyMatch(Contrasenia::esEspacio);

        List<String> cantidades = new ArrayList<>();
        if (corta) {
            cantidades.add(MINIMO + " caracteres");
        }
        if (pocosNumeros) {
            cantidades.add(NUMEROS + " números");
        }
        if (cantidades.isEmpty() && espacios) {
            throw new DatoInvalidoException("La contraseña no puede tener espacios.");
        }
        if (!cantidades.isEmpty()) {
            List<String> falta = new ArrayList<>();
            falta.add("al menos " + cantidades.getFirst());
            falta.addAll(cantidades.subList(1, cantidades.size()));
            if (espacios) {
                falta.add("ningún espacio");
            }
            throw new DatoInvalidoException("La contraseña necesita " + enumerar(falta) + ".");
        }
        if (texto.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
            throw new DatoInvalidoException("La contraseña es demasiado larga.");
        }
    }

    /** Any Unicode space or separator, and the invisible zero-width ones (they look like nothing typed). */
    private static boolean esEspacio(int c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c)
                || c == 0x200B || c == 0x200C || c == 0x200D || c == 0x2060 || c == 0xFEFF;
    }

    /** "a", "a y b", "a, b y c". */
    private static String enumerar(List<String> partes) {
        if (partes.size() == 1) {
            return partes.getFirst();
        }
        return String.join(", ", partes.subList(0, partes.size() - 1)) + " y " + partes.getLast();
    }
}
