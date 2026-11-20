-- Orders take empanadas out of stock (S3) and give them back when cancelled (D2), through the
-- public port StockDePedidos. Three new origins:
--   PEDIDO              EGRESO of the order's empanadas, when the comanda is printed
--   PRODUCCION_PEDIDO   INGRESO of the shortfall produced first (its supplies are CONSUMO_PRODUCCION,
--                       linked by lote_id like any production; never blocks: they floor at 0)
--   CANCELACION_PEDIDO  INGRESO back of what PEDIDO took; the automatic production is not undone
-- Existing rows have none of these origins and no pedido_id, so every constraint below holds.

-- The order a movement belongs to. No foreign key: pedido belongs to another module (like compra_id).
ALTER TABLE movimiento_stock
    ADD COLUMN pedido_id bigint;

-- V12 named the CHECK; replaced under the same name with the new origins.
ALTER TABLE movimiento_stock DROP CONSTRAINT movimiento_stock_origen_check;
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_origen_check
        CHECK (origen IN ('COMPRA', 'ANULACION_COMPRA', 'CORRECCION_COMPRA', 'EGRESO_MANUAL', 'AJUSTE',
                          'PRODUCCION', 'INGRESO_MANUAL', 'CONSUMO_PRODUCCION',
                          'PEDIDO', 'PRODUCCION_PEDIDO', 'CANCELACION_PEDIDO'));

-- Exactly the order origins point to an order (and they always do).
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_pedido_check
        CHECK ((pedido_id IS NOT NULL) = (origen IN ('PEDIDO', 'PRODUCCION_PEDIDO', 'CANCELACION_PEDIDO')));

-- Idempotency per order: an order moves each product once per origin (take, produce the shortfall,
-- give back). The code checks first under the stock locks; this is the last guard, and the index
-- the lookups by order use.
CREATE UNIQUE INDEX movimiento_stock_pedido_uq
    ON movimiento_stock (pedido_id, tipo_item, item_id, origen)
    WHERE pedido_id IS NOT NULL;
