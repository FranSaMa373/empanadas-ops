package com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Opening and closing hours (P1) in the shared {@code configuracion} table (V3: clave → jsonb), as
 * JSON strings "19:00". Not seeded: the 19:00–23:00 draft applies while the owner sets none.
 */
@Repository
@RequiredArgsConstructor
public class ConfiguracionPedidosRepository {

    static final String APERTURA = "pedidos.apertura";
    static final String CIERRE = "pedidos.cierre";

    private final JdbcTemplate jdbc;

    public Optional<LocalTime> apertura() {
        return hora(APERTURA);
    }

    public Optional<LocalTime> cierre() {
        return hora(CIERRE);
    }

    public void guardar(LocalTime apertura, LocalTime cierre, Instant ahora) {
        guardar(APERTURA, apertura, ahora);
        guardar(CIERRE, cierre, ahora);
    }

    private Optional<LocalTime> hora(String clave) {
        List<String> valores = jdbc.queryForList("SELECT valor #>> '{}' FROM configuracion WHERE clave = ?",
                String.class, clave);
        return valores.stream().findFirst().map(LocalTime::parse);
    }

    private void guardar(String clave, LocalTime hora, Instant ahora) {
        jdbc.update("""
                INSERT INTO configuracion (clave, valor, actualizado_en) VALUES (?, to_jsonb(?::text), ?)
                ON CONFLICT (clave) DO UPDATE SET valor = excluded.valor, actualizado_en = excluded.actualizado_en
                """, clave, hora.toString(), Timestamp.from(ahora));
    }
}
