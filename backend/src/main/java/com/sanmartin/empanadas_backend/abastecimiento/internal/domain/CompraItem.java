package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Entity
@Table(name = "compra_item")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompraItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compra_id")
    private Compra compra;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "insumo_id")
    private Insumo insumo;

    /** Already converted to the supply's base unit. */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal cantidad;

    /** Total cost of this line, not per unit. */
    @Column(name = "costo_centavos", nullable = false)
    private long costoCentavos;

    CompraItem(Compra compra, Insumo insumo, BigDecimal cantidad, long costoCentavos) {
        this.compra = compra;
        this.insumo = insumo;
        this.cantidad = cantidad;
        this.costoCentavos = costoCentavos;
    }
}
