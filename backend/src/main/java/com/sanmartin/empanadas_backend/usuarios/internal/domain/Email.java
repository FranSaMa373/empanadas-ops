package com.sanmartin.empanadas_backend.usuarios.internal.domain;
import java.util.Locale;

public class Email {
    public static String normalizar(String email) {
        if (email == null) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
