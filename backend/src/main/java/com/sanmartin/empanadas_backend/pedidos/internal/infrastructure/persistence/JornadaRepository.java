package com.sanmartin.empanadas_backend.pedidos.internal.infrastructure.persistence;

import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaJornada;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.DiaSemana;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.IntervaloJornada;
import com.sanmartin.empanadas_backend.pedidos.internal.domain.JornadaSemanal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Time;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The week's opening hours (S15) in {@code jornada_intervalo} (V20): one row per interval, a day
 * without rows is closed. Plain JDBC: a handful of rows, always read and written as a whole week.
 */
@Repository
@RequiredArgsConstructor
public class JornadaRepository {

    private final JdbcTemplate jdbc;

    public JornadaSemanal semana() {
        Map<DiaSemana, List<IntervaloJornada>> porDia = new EnumMap<>(DiaSemana.class);
        jdbc.query("SELECT dia, desde, hasta FROM jornada_intervalo ORDER BY dia, desde", rs -> {
            porDia.computeIfAbsent(DiaSemana.deNumero(rs.getInt("dia")), d -> new ArrayList<>())
                    .add(new IntervaloJornada(rs.getTime("desde").toLocalTime(), rs.getTime("hasta").toLocalTime()));
        });
        return JornadaSemanal.deGuardada(porDia);
    }

    /**
     * Replaces the whole week. The table lock makes two saves at once run one after the other (the
     * second one's DELETE would not see the rows the first inserted), so the last one wins whole.
     */
    public void reemplazar(JornadaSemanal semana) {
        jdbc.execute("LOCK TABLE jornada_intervalo IN SHARE ROW EXCLUSIVE MODE");
        jdbc.update("DELETE FROM jornada_intervalo");
        List<Object[]> filas = new ArrayList<>();
        for (DiaJornada d : semana.dias()) {
            for (IntervaloJornada i : d.intervalos()) {
                filas.add(new Object[]{(short) d.dia().numero(), Time.valueOf(i.desde()), Time.valueOf(i.hasta())});
            }
        }
        jdbc.batchUpdate("INSERT INTO jornada_intervalo (dia, desde, hasta) VALUES (?, ?, ?)", filas);
    }
}
