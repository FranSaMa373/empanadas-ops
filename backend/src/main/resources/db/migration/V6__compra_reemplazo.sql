-- A correction voids the original purchase and registers a new one pointing to it.
-- Nullable: most purchases replace nothing. UNIQUE: each row is replaced at most once
-- (editing again corrects the newest row), so the chain 1 -> 2 -> 3 has a single valid end.
ALTER TABLE compra
    ADD COLUMN reemplaza_a bigint UNIQUE REFERENCES compra (id);
