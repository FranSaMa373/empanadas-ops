package com.sanmartin.empanadas_backend.usuarios;

/**
 * The two published accounts of the public demo (S3), only under the {@code demo} profile: no bean
 * implements this without it. Their password is published on the login page, so under that profile
 * nobody can change them (S4).
 */
public interface CuentasDemo {

    String EMAIL_DUENIO = "duenio@demo.com";
    String EMAIL_EMPLEADO = "empleado@demo.com";
    /** Meets the password rule: 10+ characters, 3 digits, no spaces. */
    String PASSWORD = "empanadas123";

    /** Creates the accounts that are missing; an existing one is never changed. */
    Ids asegurar();

    /** @param duenio usuario id of {@link #EMAIL_DUENIO}; @param empleado of {@link #EMAIL_EMPLEADO} */
    record Ids(long duenio, long empleado) { }
}
