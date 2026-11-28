package com.sanmartin.empanadas_backend.shared.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Under the {@code prod} profile the app refuses to start with the CHANGE_ME placeholders
 * of deploy/env.prod.example; without a profile (dev) nothing changes.
 */
class SecretosDeEjemploProdTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SecretosDeEjemploProd.class);

    private ApplicationContextRunner prod() {
        return runner.withPropertyValues("spring.profiles.active=prod");
    }

    @Test
    void prod_no_arranca_con_la_contrasena_de_la_base_de_ejemplo() {
        prod().withPropertyValues("spring.datasource.password=CHANGE_ME_db_password")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessage("Configuración de producción inválida: DB_PASSWORD"
                                    + " (spring.datasource.password) todavía tiene el valor de ejemplo CHANGE_ME"
                                    + " de deploy/env.prod.example. Reemplazalo por una contraseña real.");
                });
    }

    @Test
    void prod_no_arranca_con_la_contrasena_del_duenio_de_ejemplo() {
        prod().withPropertyValues(
                        "spring.datasource.password=unaClaveReal123",
                        "app.bootstrap.owner-password=CHANGE_ME_owner_password")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause()
                            .isInstanceOf(IllegalStateException.class)
                            .hasMessage("Configuración de producción inválida: BOOTSTRAP_OWNER_PASSWORD"
                                    + " (app.bootstrap.owner-password) todavía tiene el valor de ejemplo CHANGE_ME"
                                    + " de deploy/env.prod.example. Reemplazalo por una contraseña real.");
                });
    }

    @Test
    void prod_arranca_con_contrasenas_reales_o_sin_contrasena_del_duenio() {
        prod().withPropertyValues(
                        "spring.datasource.password=unaClaveReal123",
                        "app.bootstrap.owner-password=otraClaveReal456")
                .run(context -> assertThat(context).hasNotFailed());
        prod().withPropertyValues(
                        "spring.datasource.password=unaClaveReal123",
                        "app.bootstrap.owner-password=")
                .run(context -> assertThat(context).hasNotFailed());
        // Unresolved ${DB_PASSWORD} (e.g. Testcontainers supplies the connection) is not a placeholder secret.
        prod().withPropertyValues("spring.datasource.password=${DB_PASSWORD_INEXISTENTE}")
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void sin_perfil_prod_los_valores_de_ejemplo_no_impiden_arrancar() {
        runner.withPropertyValues(
                        "spring.datasource.password=CHANGE_ME_db_password",
                        "app.bootstrap.owner-password=CHANGE_ME_owner_password")
                .run(context -> assertThat(context).hasNotFailed());
    }
}
