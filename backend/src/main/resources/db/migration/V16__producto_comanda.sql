-- pedidos S13, D6: each product's row in the printed comanda.
-- nombre_corto: abbreviation printed in the comanda grid ("JyQ"); null = the comanda uses the full
-- name. Up to 12 letters so it fits the 80 mm grid; stored trimmed, never empty.
-- orden_comanda: position in the comanda, from 1; new products go last.
ALTER TABLE producto
    ADD COLUMN nombre_corto text
        CONSTRAINT producto_nombre_corto_ck
            CHECK (nombre_corto IS NULL OR (char_length(nombre_corto) BETWEEN 1 AND 12)),
    ADD COLUMN orden_comanda integer;

-- Existing products in name order (active ones first, so they take 1..n like after a reorder).
UPDATE producto p
SET orden_comanda = o.orden
FROM (SELECT id, row_number() OVER (ORDER BY activo DESC, lower(nombre), id) AS orden
      FROM producto) o
WHERE p.id = o.id;

ALTER TABLE producto
    ALTER COLUMN orden_comanda SET NOT NULL,
    ADD CONSTRAINT producto_orden_comanda_ck CHECK (orden_comanda >= 1);
