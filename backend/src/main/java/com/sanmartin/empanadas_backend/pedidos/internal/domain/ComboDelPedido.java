package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A combo charged in the order, as it was when the order was taken (D3). Centavos. */
@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ComboDelPedido {

    @Column(name = "combo_id", nullable = false)
    private Long comboId;

    @Column(nullable = false)
    private String nombre;

    /** empanadas in one combo */
    @Column(nullable = false)
    private int cantidad;

    /** price of one combo */
    @Column(name = "precio_centavos", nullable = false)
    private long precio;

    @Column(nullable = false)
    private int veces;

    public ComboDelPedido(Long comboId, String nombre, int cantidad, long precio, int veces) {
        this.comboId = comboId;
        this.nombre = nombre;
        this.cantidad = cantidad;
        this.precio = precio;
        this.veces = veces;
    }
}
