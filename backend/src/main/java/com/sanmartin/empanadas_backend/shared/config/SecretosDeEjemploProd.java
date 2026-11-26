package com.sanmartin.empanadas_backend.shared.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

/**
 * Under the {@code prod} profile, refuses to start while a password still holds the
 * {@value #MARCADOR} placeholder of deploy/env.prod.example. Dev (no profile) is unaffected.
 */
@Configuration(proxyBeanMethods = false)
@Profile("prod")
class SecretosDeEjemploProd {

    static final String MARCADOR = "CHANGE_ME";

    SecretosDeEjemploProd(Environment environment) {
        verificar(environment, "spring.datasource.password", "DB_PASSWORD");
        verificar(environment, "app.bootstrap.owner-password", "BOOTSTRAP_OWNER_PASSWORD");
    }

    private static void verificar(Environment environment, String propiedad, String variable) {
        String valor;
        try {
            valor = environment.getProperty(propiedad);
        } catch (IllegalArgumentException sinResolver) {
            // ${VAR} without a value is not a placeholder secret (e.g. Testcontainers supplies the connection).
            return;
        }
        if (valor != null && valor.contains(MARCADOR)) {
            throw new IllegalStateException("Configuración de producción inválida: " + variable
                    + " (" + propiedad + ") todavía tiene el valor de ejemplo " + MARCADOR
                    + " de deploy/env.prod.example. Reemplazalo por una contraseña real.");
        }
    }
}
