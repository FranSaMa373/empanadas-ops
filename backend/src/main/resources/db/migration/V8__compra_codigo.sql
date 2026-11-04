-- Business identifier shown to people ("Compra N.º 12"). The id stays a technical key.
-- An edit replaces a purchase with a new row that INHERITS the original's code,
-- so for the user it is still the same purchase.

-- 1. Where new codes come from: a sequence of its own, independent of the id.
CREATE SEQUENCE compra_codigo_seq AS bigint;

-- 2. The column starts nullable: existing rows get their value below.
ALTER TABLE compra
    ADD COLUMN codigo bigint;

-- 3. Original purchases (they replace nobody) get 1, 2, 3... in the order they were loaded.
UPDATE compra c
SET codigo = raiz.numero
FROM (SELECT id, row_number() OVER (ORDER BY id) AS numero
      FROM compra
      WHERE reemplaza_a IS NULL) raiz
WHERE c.id = raiz.id;

-- The sequence continues after the last code already used.
SELECT setval('compra_codigo_seq', COALESCE((SELECT MAX(codigo) FROM compra), 0) + 1, false);

-- 4. Replacements inherit the code of the root of their chain (1 -> 3 -> 5: all get 1's code).
--    A recursive CTE walks the chain however long it is.
WITH RECURSIVE cadena (id, codigo) AS (
    SELECT id, codigo
    FROM compra
    WHERE reemplaza_a IS NULL                        -- start: every root with its code
    UNION ALL
    SELECT hijo.id, cadena.codigo
    FROM compra hijo
             JOIN cadena ON hijo.reemplaza_a = cadena.id  -- step: whoever replaces a row already in the chain
)
UPDATE compra c
SET codigo = cadena.codigo
FROM cadena
WHERE c.id = cadena.id
  AND c.reemplaza_a IS NOT NULL;

-- 5. Now every row has a code: make it required.
ALTER TABLE compra
    ALTER COLUMN codigo SET NOT NULL;

-- 6. A whole chain shares one code, so a plain UNIQUE would reject it.
--    What must hold: at most ONE valid (non-voided) purchase per code.
CREATE UNIQUE INDEX compra_codigo_vigente_uk ON compra (codigo) WHERE NOT anulada;

-- Lookups by code (e.g. the detail screen) use this index.
CREATE INDEX compra_codigo_idx ON compra (codigo);
