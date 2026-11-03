-- The total of a purchase is computed once, when it is registered, and stored:
-- purchases are immutable (edits replace them), so the stored value cannot drift.
-- Centavos are whole numbers: bigint, like every other money total.
ALTER TABLE compra
    ADD COLUMN total_centavos bigint;

-- Backfill: purchases that already exist get the sum of their items.
UPDATE compra c
SET total_centavos = (SELECT SUM(i.costo_centavos) FROM compra_item i WHERE i.compra_id = c.id);

-- Only now can the column be required: before the backfill every row was NULL.
-- (A CHECK alone would not stop NULLs: NULL > 0 is "unknown", which a CHECK accepts.)
ALTER TABLE compra
    ALTER COLUMN total_centavos SET NOT NULL,
    ADD CONSTRAINT compra_total_centavos_positivo CHECK (total_centavos > 0);
