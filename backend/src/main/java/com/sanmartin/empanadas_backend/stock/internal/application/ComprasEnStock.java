package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CompraAnulada;
import com.sanmartin.empanadas_backend.abastecimiento.CompraCorregida;
import com.sanmartin.empanadas_backend.abastecimiento.CompraRegistrada;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Purchases move stock. A plain synchronous {@code @EventListener} on purpose (not
 * {@code @TransactionalEventListener} nor {@code @ApplicationModuleListener}): it runs inside the
 * purchase's transaction, so the purchase and its movements are saved together or not at all.
 */
@Component
@RequiredArgsConstructor
class ComprasEnStock {

    private final StockService stock;

    @EventListener
    void on(CompraRegistrada compra) {
        stock.registrarCompra(compra);
    }

    @EventListener
    void on(CompraAnulada compra) {
        stock.anularCompra(compra);
    }

    @EventListener
    void on(CompraCorregida compra) {
        stock.corregirCompra(compra);
    }
}
