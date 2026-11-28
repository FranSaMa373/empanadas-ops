-- Pickup times every 5 minutes (ajustes S13: "Los horarios en vez de cada 15 minutos pasa a cada
-- 5 min"): the opening intervals' ends move from 15-minute to 5-minute marks, so the order screen's
-- slots (every 5 minutes inside today's intervals) and the domain check (JornadaSemanal) agree with
-- the table. Every stored row is on a 15-minute mark, hence already on a 5-minute one.
ALTER TABLE jornada_intervalo DROP CONSTRAINT jornada_intervalo_turnos_check;
ALTER TABLE jornada_intervalo ADD CONSTRAINT jornada_intervalo_turnos_check CHECK (
    date_part('minute', desde)::int % 5 = 0 AND date_part('second', desde) = 0
    AND date_part('minute', hasta)::int % 5 = 0 AND date_part('second', hasta) = 0);
