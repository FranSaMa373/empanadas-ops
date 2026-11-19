package com.sanmartin.empanadas_backend.stock.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Objects;

/**
 * Identity of a stocked item: its type plus the id it has in its own module (supply or product).
 * No foreign key: those tables belong to other modules.
 */
@Getter
@Embeddable
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemStock implements Serializable {

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_item", nullable = false)
    private TipoItem tipo;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    public ItemStock(TipoItem tipo, Long itemId) {
        this.tipo = Objects.requireNonNull(tipo);
        this.itemId = Objects.requireNonNull(itemId);
    }

    @Override
    public String toString() {
        return tipo + " " + itemId;
    }
}
