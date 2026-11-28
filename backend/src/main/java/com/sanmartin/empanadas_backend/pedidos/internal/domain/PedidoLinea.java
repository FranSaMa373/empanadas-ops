package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One product of an order: oven and fried counts, with the name and unit price frozen (D3). */
@Getter
@Entity
@Table(name = "pedido_linea")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PedidoLinea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** No relation: the product belongs to another module. */
    @Column(name = "producto_id", nullable = false, updatable = false)
    private Long productoId;

    @Column(nullable = false, updatable = false)
    private String nombre;

    @Column(name = "nombre_corto", nullable = false, updatable = false)
    private String nombreCorto;

    @Column(nullable = false, updatable = false)
    private int horno;

    @Column(nullable = false, updatable = false)
    private int frita;

    @Column(name = "precio_unidad_centavos", nullable = false, updatable = false)
    private long precioUnidad;

    PedidoLinea(LineaNueva linea) {
        this.productoId = linea.productoId();
        this.nombre = linea.nombre();
        this.nombreCorto = linea.nombreCorto();
        this.horno = linea.horno();
        this.frita = linea.frita();
        this.precioUnidad = linea.precioUnidad();
    }

    public int cantidad() {
        return horno + frita;
    }
}
