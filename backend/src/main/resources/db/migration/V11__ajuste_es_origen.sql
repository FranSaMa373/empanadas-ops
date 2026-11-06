-- An adjustment is an origin, not a type: the type says what happened to the stock (it went up
-- or down), the origin says why. Existing adjustments become an INGRESO or an EGRESO by the sign
-- of the difference they applied (never 0: an adjustment to the same value writes no movement).
UPDATE movimiento_stock
SET tipo = CASE WHEN cantidad >= 0 THEN 'INGRESO' ELSE 'EGRESO' END
WHERE tipo = 'AJUSTE';

-- V10 declared the CHECK inline, so PostgreSQL named it <table>_<column>_check: the same name on
-- every database V10 ran on, fresh or not. It is replaced under that same name.
ALTER TABLE movimiento_stock DROP CONSTRAINT movimiento_stock_tipo_check;
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_tipo_check CHECK (tipo IN ('INGRESO', 'EGRESO'));
