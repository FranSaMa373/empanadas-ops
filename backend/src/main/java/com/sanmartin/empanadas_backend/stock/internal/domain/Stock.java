package com.sanmartin.empanadas_backend.stock.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

/**
 * The stock of one item and the owner of its movements: every change is decided here, applied to
 * the balance and returned as the {@link Movimiento} that records it, so a balance can never move
 * without its ledger line. The balance is a cache of the sum of the movements (rebuildable from
 * them); the history itself is never loaded, the caller only appends the returned movement.
 * Never below zero.
 */
@Getter
@Entity
@Table(name = "saldo_stock")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stock {

    /** The scale of the columns: a finer quantity would be rounded by the database without notice. */
    public static final int ESCALA = 4;

    @EmbeddedId
    private ItemStock item;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal cantidad;

    /** Second guard behind the row lock (SELECT ... FOR UPDATE) every change takes. */
    @Version
    private long version;

    /** A stock with nothing in it; in the database a missing row means the same. */
    public Stock(ItemStock item) {
        this.item = Objects.requireNonNull(item);
        this.cantidad = BigDecimal.ZERO;
    }

    public Movimiento ingresar(BigDecimal c, ContextoMovimiento contexto) {
        exigirPositiva(c);
        cantidad = cantidad.add(c);
        return new Movimiento(this, c, null, contexto);
    }

    /**
     * Tops the stock up to {@code necesario} when it has less (an order's production, S1 of
     * ajustes-pedidos): an INGRESO of exactly the difference, valued at {@code costoUnitario}.
     *
     * @param costoUnitario the supply's last price; null when it was never bought
     * @return empty when the stock already covers it: nothing to add
     */
    public Optional<Movimiento> completarHasta(BigDecimal necesario, ContextoMovimiento contexto,
                                               BigDecimal costoUnitario) {
        exigirPositiva(necesario);
        BigDecimal faltante = necesario.subtract(cantidad);
        if (faltante.signum() <= 0) {
            return Optional.empty();
        }
        cantidad = necesario;
        return Optional.of(new Movimiento(this, faltante, null, contexto, costoUnitario));
    }

    /** @throws StockInsuficiente when the stock does not cover {@code c}; nothing changes then */
    public Movimiento egresar(BigDecimal c, ContextoMovimiento contexto) {
        exigirPositiva(c);
        if (cantidad.compareTo(c) < 0) {
            throw new StockInsuficiente(item, cantidad, c);
        }
        cantidad = cantidad.subtract(c);
        return new Movimiento(this, c.negate(), null, contexto);
    }

    /**
     * Removes up to {@code c}, stopping at zero. Only for undoing purchases (annul/correct), where
     * the stock may already have been used; the user decided the balance just stops at zero. The
     * movement records what was actually removed, and what was asked when the floor cut it.
     */
    public Movimiento egresarHastaCero(BigDecimal c, ContextoMovimiento contexto) {
        exigirPositiva(c);
        BigDecimal quitado = cantidad.min(c);
        cantidad = cantidad.subtract(quitado);
        BigDecimal solicitada = quitado.compareTo(c) < 0 ? c.negate() : null;
        return new Movimiento(this, quitado.negate(), solicitada, contexto);
    }

    /**
     * Sets the stock to what the user counted; the movement is an INGRESO or an EGRESO by the sign
     * of the difference.
     *
     * @return empty when the count equals the stock: nothing changed, nothing to record
     */
    public Optional<Movimiento> ajustar(BigDecimal contado, ContextoMovimiento contexto) {
        if (contado == null || contado.signum() < 0) {
            throw new IllegalArgumentException("A count cannot be negative: " + contado);
        }
        exigirEscala(contado);
        BigDecimal delta = contado.subtract(cantidad);
        if (delta.signum() == 0) {
            return Optional.empty();
        }
        cantidad = contado;
        return Optional.of(new Movimiento(this, delta, null, contexto));
    }

    private static void exigirPositiva(BigDecimal c) {
        if (c == null || c.signum() <= 0) {
            throw new IllegalArgumentException("A stock quantity must be positive: " + c);
        }
        exigirEscala(c);
    }

    private static void exigirEscala(BigDecimal c) {
        if (c.stripTrailingZeros().scale() > ESCALA) {
            throw new IllegalArgumentException("A stock quantity has at most %d decimals: %s".formatted(ESCALA, c));
        }
    }
}
