package com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.NumeroDelDia;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/**
 * The order number of each business day (S9, D1), in {@code pedido_numero_dia}. Plain JDBC: one
 * atomic upsert, no entity worth mapping.
 */
@Repository
@RequiredArgsConstructor
public class NumerosDelDiaRepository {

    private final JdbcTemplate jdbc;

    /**
     * Takes the next number of the day. The upsert locks the day's row until the caller's
     * transaction ends: a simultaneous order waits and gets the following number; if the order is
     * rolled back, its number is given back with it.
     */
    public int tomarSiguiente(LocalDate fecha) {
        return jdbc.queryForObject("""
                INSERT INTO pedido_numero_dia (fecha, ultimo) VALUES (?, 1)
                ON CONFLICT (fecha) DO UPDATE SET ultimo = pedido_numero_dia.ultimo + 1
                RETURNING ultimo
                """, Integer.class, Date.valueOf(fecha));
    }

    /** The number the next order would get, without taking it (the screen shows it as a hint). */
    public int proximo(LocalDate fecha) {
        List<Integer> ultimo = jdbc.queryForList("SELECT ultimo FROM pedido_numero_dia WHERE fecha = ?",
                Integer.class, Date.valueOf(fecha));
        return NumeroDelDia.siguiente(ultimo.isEmpty() ? null : ultimo.getFirst());
    }

    /**
     * Serializes everything that moves the money of a day (paying, annulling a payment) with its
     * cash close, so a payment never slips in between the close's sums and its insert. A transaction
     * advisory lock: released on commit or rollback.
     */
    public void bloquearCaja(LocalDate fecha) {
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(?, ?)", Object.class, CAJA, (int) fecha.toEpochDay());
    }

    /** Namespace of the advisory locks of the cash close. */
    private static final int CAJA = 18_007;
}
