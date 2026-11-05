package com.sanmartin.empanadas_backend.stock.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Current balance of one item: a cache of the sum of its movements, rebuildable from them.
 * Never below zero. Callers that must warn the user check {@link #alcanza} first and build the
 * message; {@link #egresar} only guards the invariant.
 */
@Getter
@Entity
@Table(name = "saldo_stock")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Saldo {

    @EmbeddedId
    private ItemStock item;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal cantidad;

    /** A balance with nothing in it; in the database a missing row means the same. */
    public Saldo(ItemStock item) {
        this.item = Objects.requireNonNull(item);
        this.cantidad = BigDecimal.ZERO;
    }

    public void ingresar(BigDecimal c) {
        exigirPositiva(c);
        cantidad = cantidad.add(c);
    }

    public boolean alcanza(BigDecimal c) {
        return cantidad.compareTo(c) >= 0;
    }

    public void egresar(BigDecimal c) {
        exigirPositiva(c);
        if (!alcanza(c)) {
            throw new IllegalStateException("Not enough stock of %s: %s, asked %s".formatted(item, cantidad, c));
        }
        cantidad = cantidad.subtract(c);
    }

    /**
     * Removes up to {@code c}, stopping at zero. Only for undoing purchases (annul/correct): the
     * stock may already have been used, and the user decided the balance just stops at zero.
     *
     * @return what was actually removed, between 0 and {@code c}
     */
    public BigDecimal egresarHastaCero(BigDecimal c) {
        exigirPositiva(c);
        BigDecimal quitado = cantidad.min(c);
        cantidad = cantidad.subtract(quitado);
        return quitado;
    }

    /**
     * Sets the balance to what the user counted.
     *
     * @return the signed difference (counted − previous); zero when nothing changed
     */
    public BigDecimal ajustar(BigDecimal contado) {
        if (contado == null || contado.signum() < 0) {
            throw new IllegalArgumentException("A count cannot be negative: " + contado);
        }
        BigDecimal delta = contado.subtract(cantidad);
        cantidad = contado;
        return delta;
    }

    private static void exigirPositiva(BigDecimal c) {
        if (c == null || c.signum() <= 0) {
            throw new IllegalArgumentException("A stock quantity must be positive: " + c);
        }
    }
}
