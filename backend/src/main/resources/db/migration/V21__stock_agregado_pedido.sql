-- An order's automatic production no longer floors a short supply at 0 (S1 of ajustes-pedidos):
-- the missing quantity is added first, then the recipe's full share is spent. New origin:
--   AGREGADO_PEDIDO  INGRESO of exactly what a supply lacked for an order's production, valued at
--                    the supply's last price (costo_unitario; null when it was never bought). It
--                    points to the production batch by lote_id, like the CONSUMO_PRODUCCION that
--                    follows it. No purchase is recorded.
-- Existing rows have neither this origin nor a costo_unitario, so every constraint below holds.

-- Centavos per base unit, like insumo.costo_unitario (scale 6): what the added supply was valued at.
ALTER TABLE movimiento_stock
    ADD COLUMN costo_unitario numeric(18, 6);

-- V17 named the CHECK; replaced under the same name with the new origin.
ALTER TABLE movimiento_stock DROP CONSTRAINT movimiento_stock_origen_check;
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_origen_check
        CHECK (origen IN ('COMPRA', 'ANULACION_COMPRA', 'CORRECCION_COMPRA', 'EGRESO_MANUAL', 'AJUSTE',
                          'PRODUCCION', 'INGRESO_MANUAL', 'CONSUMO_PRODUCCION',
                          'PEDIDO', 'PRODUCCION_PEDIDO', 'CANCELACION_PEDIDO', 'AGREGADO_PEDIDO'));

-- Only an automatic addition carries a price; it is always a supply ingress of a production batch.
-- (It has no pedido_id: movimiento_stock_pedido_check of V17 keeps it out of the order origins.)
ALTER TABLE movimiento_stock
    ADD CONSTRAINT movimiento_stock_agregado_check
        CHECK ((costo_unitario IS NULL OR origen = 'AGREGADO_PEDIDO')
            AND (origen <> 'AGREGADO_PEDIDO'
                OR (tipo = 'INGRESO' AND tipo_item = 'INSUMO' AND lote_id IS NOT NULL)));
