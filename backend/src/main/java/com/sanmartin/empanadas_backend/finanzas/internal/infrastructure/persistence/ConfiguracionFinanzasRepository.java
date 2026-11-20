package com.sanmartin.empanadas_backend.finanzas.internal.infrastructure.persistence;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The module's settings in the shared {@code configuracion} table (V3: clave → jsonb valor).
 * Plain JDBC: one key, a number, no entity worth mapping.
 */
@Repository
@RequiredArgsConstructor
public class ConfiguracionFinanzasRepository {

    static final String DIAS_ABIERTOS = "finanzas.dias_abiertos";

    private final JdbcTemplate jdbc;

    public Optional<Integer> diasAbiertos() {
        List<Integer> valores = jdbc.queryForList(
                "SELECT (valor #>> '{}')::integer FROM configuracion WHERE clave = ?", Integer.class, DIAS_ABIERTOS);
        return valores.stream().findFirst();
    }

    public void guardarDiasAbiertos(int dias, Instant ahora) {
        jdbc.update("""
                INSERT INTO configuracion (clave, valor, actualizado_en) VALUES (?, to_jsonb(?::integer), ?)
                ON CONFLICT (clave) DO UPDATE SET valor = excluded.valor, actualizado_en = excluded.actualizado_en
                """, DIAS_ABIERTOS, dias, Timestamp.from(ahora));
    }
}
