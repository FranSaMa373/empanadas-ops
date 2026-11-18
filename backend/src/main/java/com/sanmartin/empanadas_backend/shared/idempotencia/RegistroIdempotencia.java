package com.sanmartin.empanadas_backend.shared.idempotencia;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The {@code idempotencia} table, with plain JDBC: no entity, and every statement must run on the
 * connection of the transaction the command runs in (JdbcTemplate joins the JPA transaction).
 */
@Repository
@RequiredArgsConstructor
class RegistroIdempotencia {

    /** What a committed key remembers about its request and its answer. */
    record Guardada(String operacion, String hashCuerpo, int estadoHttp, String respuesta) { }

    private final JdbcTemplate jdbc;

    /**
     * Takes the key for this request, or returns the request that already took it.
     * <p>
     * {@code ON CONFLICT DO NOTHING} waits on the primary key while another transaction holds the same
     * key uncommitted: if that one commits, nothing is inserted and its row is read; if it rolls back,
     * this insert succeeds and the command runs. An expired key (older than {@code vencidaAntesDe}) is
     * deleted first, so it behaves as new even before the daily cleanup ran.
     *
     * @return empty when the key was taken now (run the command); the stored request otherwise
     */
    Optional<Guardada> reservar(long usuarioId, UUID clave, String operacion, String hashCuerpo, int estadoHttp,
                                Instant ahora, Instant vencidaAntesDe) {
        jdbc.update("DELETE FROM idempotencia WHERE usuario_id = ? AND clave = ? AND creada_en < ?",
                usuarioId, clave, Timestamp.from(vencidaAntesDe));
        int insertadas = jdbc.update("""
                INSERT INTO idempotencia (clave, usuario_id, operacion, hash_cuerpo, estado_http, creada_en)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (usuario_id, clave) DO NOTHING
                """, clave, usuarioId, operacion, hashCuerpo, estadoHttp, Timestamp.from(ahora));
        if (insertadas == 1) {
            return Optional.empty();
        }
        List<Guardada> guardadas = jdbc.query("""
                SELECT operacion, hash_cuerpo, estado_http, respuesta::text
                FROM idempotencia WHERE usuario_id = ? AND clave = ?
                """, (rs, i) -> new Guardada(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4)),
                usuarioId, clave);
        if (guardadas.isEmpty()) {
            // Deleted between the insert and the read (the cleanup, at the 24 h edge): a new key again.
            return reservar(usuarioId, clave, operacion, hashCuerpo, estadoHttp, ahora, vencidaAntesDe);
        }
        return Optional.of(guardadas.getFirst());
    }

    /** The answer of the command that took the key; null = no body (204). Same transaction as the key. */
    void responder(long usuarioId, UUID clave, String respuesta) {
        jdbc.update("UPDATE idempotencia SET respuesta = ?::jsonb WHERE usuario_id = ? AND clave = ?",
                respuesta, usuarioId, clave);
    }

    /** @return how many expired keys were deleted */
    int borrarVencidas(Instant vencidaAntesDe) {
        return jdbc.update("DELETE FROM idempotencia WHERE creada_en < ?", Timestamp.from(vencidaAntesDe));
    }
}
