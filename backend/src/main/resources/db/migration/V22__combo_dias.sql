-- Combos by weekday (ajustes S12): the days a combo applies on, 1 = lunes … 7 = domingo (ISO, like
-- jornada_intervalo.dia). A combo without rows applies every day, so the existing combos keep
-- applying every day without any data change. On a day it does not apply the automatic price
-- simply skips it ("No se aplica, sin aviso").
CREATE TABLE combo_dia
(
    combo_id bigint   NOT NULL REFERENCES combo (id) ON DELETE CASCADE,
    dia      smallint NOT NULL CHECK (dia BETWEEN 1 AND 7),
    PRIMARY KEY (combo_id, dia)
);
