package com.sanmartin.empanadas_backend.productos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.*;

/**
 * Recipe of one product: what one batch takes and how many empanadas it yields.
 * Loaded per empanada, it is simply rinde = 1. Child of {@link Producto}: no repository of its own.
 */
@Getter
@Entity
@Table(name = "receta")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Receta {

    /** Same value as the product id (@MapsId): one recipe per product, no id of its own. */
    @Id
    @Column(name = "producto_id")
    private Long productoId;

    @Getter(AccessLevel.NONE)
    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(nullable = false)
    private int rinde;

    @OneToMany(mappedBy = "receta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<IngredienteReceta> ingredientes = new ArrayList<>();

    Receta(Producto producto, int rinde, List<LineaReceta> lineas) {
        this.producto = producto;
        replace(rinde, lineas);
    }

    public List<IngredienteReceta> getIngredientes() {
        return Collections.unmodifiableList(ingredientes);
    }

    /**
     * Validates everything first, then changes: an invalid call leaves the recipe as it was.
     * Rows are updated in place by supply: deleting and re-inserting the same supply in one flush
     * would hit UNIQUE (producto_id, insumo_id), because Hibernate inserts before it deletes.
     */
    void replace(int rinde, List<LineaReceta> lineas) {
        Map<Long, BigDecimal> nuevas = validar(rinde, lineas);
        this.rinde = rinde;
        ingredientes.removeIf(i -> !nuevas.containsKey(i.getInsumoId()));
        for (IngredienteReceta existente : ingredientes) {
            existente.changeCantidad(nuevas.remove(existente.getInsumoId()));
        }
        nuevas.forEach((insumoId, cantidad) -> ingredientes.add(new IngredienteReceta(this, insumoId, cantidad)));
    }

    /** @return supply id -> quantity, in the caller's order */
    private static Map<Long, BigDecimal> validar(int rinde, List<LineaReceta> lineas) {
        if (rinde < 1) {
            throw new DatoInvalidoException("El rinde debe ser al menos 1");
        }
        if (lineas == null || lineas.isEmpty()) {
            throw new DatoInvalidoException("La receta debe tener al menos un ingrediente");
        }
        Map<Long, BigDecimal> porInsumo = new LinkedHashMap<>();
        for (LineaReceta linea : lineas) {
            if (linea.insumoId() == null) {
                throw new DatoInvalidoException("Falta el insumo");
            }
            if (linea.cantidad() == null || linea.cantidad().signum() <= 0) {
                throw new DatoInvalidoException("La cantidad debe ser mayor a cero");
            }
            if (porInsumo.put(linea.insumoId(), linea.cantidad()) != null) {
                throw new DatoInvalidoException("Un insumo aparece más de una vez en la receta");
            }
        }
        return porInsumo;
    }
}
