package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Objects;

/**
 * The tarifa of a product other than Común. No row = Común, so a new product needs nothing here
 * and {@code productos} knows nothing about prices.
 */
@Getter
@Entity
@Table(name = "producto_tarifa")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AsignacionTarifa {

    /** Product of module productos: no foreign key, checked through RecetasProductos. */
    @Id
    @Column(name = "producto_id")
    private Long productoId;

    @Column(name = "tarifa_id", nullable = false)
    private Long tarifaId;

    public AsignacionTarifa(Long productoId, Long tarifaId) {
        this.productoId = Objects.requireNonNull(productoId);
        this.tarifaId = Objects.requireNonNull(tarifaId);
    }

    public void reassign(Long tarifaId) {
        this.tarifaId = Objects.requireNonNull(tarifaId);
    }
}
