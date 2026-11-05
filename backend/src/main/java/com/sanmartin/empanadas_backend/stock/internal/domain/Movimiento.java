package com.sanmartin.empanadas_backend.stock.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * One line of the ledger. Immutable: never edited or deleted, a mistake is fixed with another
 * movement. Built from the {@link Saldo} AFTER applying the change, so {@code saldo} is the
 * balance after this movement and the ledger can be read like a bank statement.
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

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_item", nullable = false)
    private TipoItem tipoItem;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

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

    @Column(name = "compra_id")
    private Long compraId;

    /** "CO-12", copied so the ledger reads without asking abastecimiento. */
    @Column(name = "compra_codigo")
    private String compraCodigo;

    /** The empanada ingress that caused this supply egress. */
    @Column(name = "lote_id")
    private Long loteId;

    private String motivo;

    /** Usuario id; no foreign key, users belong to another module. */
    @Column(name = "registrado_por", nullable = false)
    private Long registradoPor;

    @Column(name = "registrado_en", nullable = false)
    private Instant registradoEn;

    /**
     * @param despues the balance with the change already applied
     */
    @Builder(builderMethodName = "de")
    private Movimiento(Saldo despues, TipoMovimiento tipo, OrigenMovimiento origen, BigDecimal cantidad,
                       BigDecimal solicitada, Long compraId, String compraCodigo, Long loteId, String motivo,
                       Long registradoPor, Instant registradoEn) {
        if (cantidad.signum() == 0 && solicitada == null) {
            throw new IllegalArgumentException("A movement without quantity only makes sense when the floor cut it");
        }
        this.tipoItem = despues.getItem().getTipo();
        this.itemId = despues.getItem().getItemId();
        this.saldo = despues.getCantidad();
        this.tipo = Objects.requireNonNull(tipo);
        this.origen = Objects.requireNonNull(origen);
        this.cantidad = cantidad;
        this.solicitada = solicitada;
        this.compraId = compraId;
        this.compraCodigo = compraCodigo;
        this.loteId = loteId;
        this.motivo = (motivo == null || motivo.isBlank()) ? null : motivo.strip();
        this.registradoPor = Objects.requireNonNull(registradoPor);
        this.registradoEn = Objects.requireNonNull(registradoEn);
    }
}
