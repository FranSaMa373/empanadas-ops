-- Weekly opening hours (pedidos S15): for each weekday (1 = lunes … 7 = domingo) zero or more
-- intervals [desde, hasta] on 15-minute marks, within the same day (D1: nights past midnight are
-- not handled). A day without rows is closed (only Mostrador). "Días que abre" is no longer stored:
-- it is the number of days with at least one interval (finanzas reads it through pedidos' port).
-- Non-overlap is checked by the domain (JornadaSemanal); the whole week is replaced at once.
CREATE TABLE jornada_intervalo
(
    dia   smallint NOT NULL CHECK (dia BETWEEN 1 AND 7),
    desde time     NOT NULL,
    hasta time     NOT NULL,
    PRIMARY KEY (dia, desde),
    CONSTRAINT jornada_intervalo_orden_check CHECK (desde < hasta),
    CONSTRAINT jornada_intervalo_turnos_check CHECK (
        date_part('minute', desde)::int % 15 = 0 AND date_part('second', desde) = 0
        AND date_part('minute', hasta)::int % 15 = 0 AND date_part('second', hasta) = 0)
);

-- The single opening/closing (P1, 19:00–23:00 when never set) becomes one interval per day. The
-- old 'finanzas.dias_abiertos' only said how many days, not which ones, so it cannot pick days:
-- every day of the week is seeded and the owner closes the ones that do not open.
INSERT INTO jornada_intervalo (dia, desde, hasta)
SELECT d,
       coalesce((SELECT (valor #>> '{}')::time FROM configuracion WHERE clave = 'pedidos.apertura'), '19:00'),
       coalesce((SELECT (valor #>> '{}')::time FROM configuracion WHERE clave = 'pedidos.cierre'), '23:00')
FROM generate_series(1, 7) AS d;

DELETE FROM configuracion WHERE clave IN ('pedidos.apertura', 'pedidos.cierre', 'finanzas.dias_abiertos');
