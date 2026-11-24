package com.sanmartin.empanadas_backend.stock.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One line of the ledger. Immutable: never edited or deleted, a mistake is fixed with another
 * movement. Only {@link Stock} creates it, right after applying the change, so {@code saldo} is
 * the balance after this movement and the ledger reads like a bank statement.
 */
@Getter
@Entity
@Immutable
@Table(name = "movimiento_stock")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Movimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Columns tipo_item and item_id; the database ties them to the item's saldo_stock row (V12). */
    @Embedded
    private ItemStock item;

    /** Derived from the sign of {@code cantidad}: never chosen by the caller. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimiento tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrigenMovimiento origen;

    /** Signed, what was actually applied: the movements of an item add up to its balance. */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal cantidad;

    /** Signed amount that was asked when the zero floor cut it; null when nothing was cut. */
    @Column(precision = 18, scale = 4)
    private BigDecimal solicitada;

    /** Balance after this movement. */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal saldo;

    // The columns of the Referencia: at most one kind is filled, see referencia().
    @Column(name = "compra_id")
    private Long compraId;

    @Column(name = "compra_codigo")
    private String compraCodigo;

    @Column(name = "lote_id")
    private Long loteId;

    @Column(name = "pedido_id")
    private Long pedidoId;

    private String motivo;

    /** What an AGREGADO_PEDIDO was valued at: centavos per base unit; null otherwise or when never bought. */
    @Column(name = "costo_unitario", precision = 18, scale = 6)
    private BigDecimal costoUnitario;

    /** Usuario id; no foreign key, users belong to another module. */
    @Column(name = "registrado_por", nullable = false)
    private Long registradoPor;

    @Column(name = "registrado_en", nullable = false)
    private Instant registradoEn;

    /**
     * @param despues    the stock with the change already applied
     * @param cantidad   signed, what was applied; its sign is the type
     * @param solicitada signed amount asked when the zero floor cut it, else null
     */
    Movimiento(Stock despues, BigDecimal cantidad, BigDecimal solicitada, ContextoMovimiento contexto) {
        this(despues, cantidad, solicitada, contexto, null);
    }

    /** @param costoUnitario only for an AGREGADO_PEDIDO (the database checks it, V21) */
    Movimiento(Stock despues, BigDecimal cantidad, BigDecimal solicitada, ContextoMovimiento contexto,
               BigDecimal costoUnitario) {
        if (cantidad.signum() == 0 && solicitada == null) {
            throw new IllegalArgumentException("A movement without quantity only makes sense when the floor cut it");
        }
        this.item = despues.getItem();
        this.saldo = despues.getCantidad();
        this.tipo = cantidad.signum() > 0 ? TipoMovimiento.INGRESO : TipoMovimiento.EGRESO;
        this.cantidad = cantidad;
        this.solicitada = solicitada;
        this.origen = contexto.origen();
        this.motivo = contexto.motivo();
        this.registradoPor = contexto.usuarioId();
        this.registradoEn = contexto.instante();
        this.costoUnitario = costoUnitario;
        switch (contexto.referencia()) {
            case Referencia.DeCompra compra -> {
                this.compraId = compra.compraId();
                this.compraCodigo = compra.codigo();
            }
            case Referencia.DeLote lote -> this.loteId = lote.loteId();
            case Referencia.DePedido pedido -> this.pedidoId = pedido.pedidoId();
            case Referencia.Ninguna ninguna -> { }
        }
    }

    public Referencia referencia() {
        if (compraId != null) {
            return new Referencia.DeCompra(compraId, compraCodigo);
        }
        if (pedidoId != null) {
            return new Referencia.DePedido(pedidoId);
        }
        return loteId != null ? new Referencia.DeLote(loteId) : Referencia.NINGUNA;
    }
}
