package com.sanmartin.empanadas_backend.productos.internal.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** One supply in a recipe, by id: Insumo belongs to another module and is never referenced as an entity. */
@Getter
@Entity
@Table(name = "receta_ingrediente")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IngredienteReceta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id")
    private Receta receta;

    @Column(name = "insumo_id", nullable = false)
    private Long insumoId;

    /** Raw, in the supply's base unit (g, ml, u). Validated by {@link Receta}. */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal cantidad;

    IngredienteReceta(Receta receta, Long insumoId, BigDecimal cantidad) {
        this.receta = receta;
        this.insumoId = insumoId;
        this.cantidad = cantidad;
    }

    void changeCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }
}
