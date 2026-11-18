-- Rules the stock code already keeps, now also guarded by the database (class-by-class review,
-- S18). The code stays the first line; these make a bug fail loudly instead of writing a ledger
-- that lies. V10 and V11 are left as they ran.
--
-- Existing rows already satisfy every constraint below (on a database that ran V10/V11 too):
-- every movement is written after its balance row was created and locked, nothing deletes balance
-- rows; INGRESO rows always add a positive amount and EGRESO rows a negative one or 0 (only when
-- the zero floor cut a purchase undo), V11 typed old adjustments by that same sign; origins are
-- only the enum's values; and a purchase writes at most one movement per supply and origin. If a
-- hand-edited database broke one of them, this migration fails instead of hiding it.

-- Optimistic version of the balance row (@Version on Stock). Rows are still locked with
-- SELECT ... FOR UPDATE; the version is the second guard if a write ever skips the lock.
ALTER TABLE saldo_stock
    ADD COLUMN version bigint NOT NULL DEFAULT 0;

-- A movement belongs to an existing balance: the stock of an item owns its movements, so an
-- orphan movement (or a deleted balance with history) is a bug. Covered by movimiento_stock_item_idx.
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_saldo_fk
        FOREIGN KEY (tipo_item, item_id) REFERENCES saldo_stock (tipo_item, item_id);

-- The type says where the stock went, so it must agree with the sign of what was applied. An
-- EGRESO may be 0 only when the zero floor cut it (V10's check then requires `solicitada`).
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_tipo_signo_check
        CHECK ((tipo = 'INGRESO' AND cantidad > 0) OR (tipo = 'EGRESO' AND cantidad <= 0));

-- The origins OrigenMovimiento knows; a typo or a removed value would otherwise be stored as text.
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_origen_check
        CHECK (origen IN ('COMPRA', 'ANULACION_COMPRA', 'CORRECCION_COMPRA', 'EGRESO_MANUAL', 'AJUSTE',
                          'PRODUCCION', 'INGRESO_MANUAL', 'CONSUMO_PRODUCCION'));

-- A purchase moves each supply once per origin (register, annul, or the net correction): a
-- purchase event handled twice would otherwise count the stock twice.
CREATE UNIQUE INDEX movimiento_stock_compra_uq
    ON movimiento_stock (compra_id, item_id, origen)
    WHERE compra_id IS NOT NULL;
