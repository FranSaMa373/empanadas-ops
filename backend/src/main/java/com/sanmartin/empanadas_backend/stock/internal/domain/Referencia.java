package com.sanmartin.empanadas_backend.stock.internal.domain;

import java.util.Objects;

/**
 * What a movement points to, besides its item. Sealed so a movement can never point to a purchase
 * and a batch at once, and the compiler lists every case where it is read.
 */
public sealed interface Referencia {

    /** No other record: manual commands and adjustments. */
    Ninguna NINGUNA = new Ninguna();

    /**
     * A purchase moved the stock.
     *
     * @param codigo "CO-12", copied so the ledger reads without asking abastecimiento
     */
    record DeCompra(Long compraId, String codigo) implements Referencia {
        public DeCompra {
            Objects.requireNonNull(compraId);
            Objects.requireNonNull(codigo);
        }
    }

    /**
     * A supply spent by an empanada ingress ("Usar insumos actuales").
     *
     * @param loteId the id of the empanadas' INGRESO movement
     */
    record DeLote(Long loteId) implements Referencia {
        public DeLote {
            Objects.requireNonNull(loteId);
        }
    }

    /**
     * An order moved the empanadas (origins PEDIDO, PRODUCCION_PEDIDO, CANCELACION_PEDIDO).
     *
     * @param pedidoId the order's id in the orders module; no foreign key
     */
    record DePedido(Long pedidoId) implements Referencia {
        public DePedido {
            Objects.requireNonNull(pedidoId);
        }
    }

    record Ninguna() implements Referencia { }
}
