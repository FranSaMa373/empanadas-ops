package com.sanmartin.empanadas_backend.demo;

import com.sanmartin.empanadas_backend.usuarios.CuentasDemo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Loads the demo (S2, S3) once the app is ready, only under the {@code demo} profile. Runs after every
 * {@code ApplicationRunner} (BootstrapOwner included), never before them.
 *
 * <ul>
 *   <li>The demo users are created with the data, and recreated when missing only in a database that holds
 *       the marker; never in a database with business data and no marker.</li>
 *   <li>The data is loaded once: the marker {@value #MARCA} in {@code configuracion} is written in the same
 *       transaction, first, so a restart (or a second instance starting at the same time, which waits on the
 *       marker's row) finds it and loads nothing.</li>
 *   <li>A database that already holds business data without the marker is never mixed with fictitious data:
 *       nothing is written and a warning is logged.</li>
 *   <li>A failure is logged and rolled back whole; the app keeps starting.</li>
 * </ul>
 */
@Component
@Profile("demo")
class CargaDemo {

    static final String MARCA = "demo.datos_cargados";

    private static final Logger log = LoggerFactory.getLogger(CargaDemo.class);

    enum Resultado { CARGADOS, YA_CARGADOS, HABIA_DATOS }

    private final CuentasDemo cuentas;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaccion;
    private final Clock clock;

    CargaDemo(CuentasDemo cuentas, JdbcTemplate jdbc, TransactionTemplate transaccion, Clock clock) {
        this.cuentas = cuentas;
        this.jdbc = jdbc;
        this.transaccion = transaccion;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    void alEstarLista() {
        try {
            long inicio = System.nanoTime();
            Resultado resultado = cargar();
            switch (resultado) {
                case CARGADOS -> log.info("Datos de la demo cargados en {} ms", (System.nanoTime() - inicio) / 1_000_000);
                case YA_CARGADOS -> log.info("Los datos de la demo ya estaban cargados");
                case HABIA_DATOS -> log.warn("La base ya tiene datos del negocio sin la marca {}: no se cargan los "
                        + "datos de la demo", MARCA);
            }
        } catch (RuntimeException e) {
            log.error("No se pudieron cargar los datos de la demo; la aplicación sigue sin ellos", e);
        }
    }

    Resultado cargar() {
        Instant ahora = clock.instant();
        Resultado resultado = transaccion.execute(estado -> {
            int marcada = jdbc.update("INSERT INTO configuracion (clave, valor, actualizado_en) "
                    + "VALUES (?, to_jsonb(?::text), ?) ON CONFLICT (clave) DO NOTHING",
                    MARCA, ahora.toString(), OffsetDateTime.ofInstant(ahora, ZoneOffset.UTC));
            if (marcada == 0) {
                return Resultado.YA_CARGADOS;
            }
            // A shop database with the profile turned on by mistake: no data and, above all, no public
            // demo accounts (their password is published).
            if (hayDatosDelNegocio()) {
                estado.setRollbackOnly();
                return Resultado.HABIA_DATOS;
            }
            new GeneradorDemo(jdbc, cuentas.asegurar(), ahora).cargar();
            return Resultado.CARGADOS;
        });
        if (resultado == Resultado.YA_CARGADOS) {
            // Only a database that holds the marker is a demo database: recreate a missing demo user there.
            cuentas.asegurar();
        }
        return resultado;
    }

    private boolean hayDatosDelNegocio() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM insumo) OR EXISTS "
                + "(SELECT 1 FROM producto) OR EXISTS (SELECT 1 FROM compra) OR EXISTS (SELECT 1 FROM pedido) OR "
                + "EXISTS (SELECT 1 FROM costo_fijo) OR EXISTS (SELECT 1 FROM combo) OR EXISTS "
                + "(SELECT 1 FROM movimiento_stock)", Boolean.class));
    }
}
