package com.sanmartin.empanadas_backend.usuarios.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;

import java.util.Locale;
import java.util.regex.Pattern;

public class Email {

    /** Something@something.tld, no spaces: the login, not a full RFC 5322 check. */
    private static final Pattern FORMA = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final int MAXIMO = 254;

    public static String normalizar(String email) {
        if (email == null) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** Normalized, or 400 when it does not look like an email. */
    public static String validar(String email) {
        String normalizado = normalizar(email);
        if (normalizado == null || normalizado.length() > MAXIMO || !FORMA.matcher(normalizado).matches()) {
            throw new DatoInvalidoException("El email no es válido.");
        }
        return normalizado;
    }
}
