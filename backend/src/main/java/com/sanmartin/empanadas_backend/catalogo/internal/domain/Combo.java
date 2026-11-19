package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * A fixed number of empanadas at a fixed price, built by the owner ("2 docenas y media con lomo").
 * The tarifas it admits say which empanadas can go in it.
 */
@Getter
@Entity
@Table(name = "combo")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Combo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private int cantidad;

    /** Centavos. */
    @Column(nullable = false)
    private long precio;

    @ElementCollection
    @CollectionTable(name = "combo_tarifa", joinColumns = @JoinColumn(name = "combo_id"))
    @Column(name = "tarifa_id")
    private Set<Long> tarifaIds = new HashSet<>();

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private long version;

    /** Whether the tarifas exist and are active is checked by the service. */
    public Combo(String nombre, Integer cantidad, Long precio, Collection<Long> tarifaIds) {
        update(nombre, cantidad, precio, tarifaIds);
    }

    public void update(String nombre, Integer cantidad, Long precio, Collection<Long> tarifaIds) {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("El nombre es obligatorio");
        }
        if (cantidad == null || cantidad <= 0) {
            throw new DatoInvalidoException("La cantidad de empanadas tiene que ser mayor a 0");
        }
        if (precio == null || precio <= 0) {
            throw new DatoInvalidoException("El precio tiene que ser mayor a 0");
        }
        if (tarifaIds == null || tarifaIds.isEmpty()) {
            throw new DatoInvalidoException("El combo tiene que admitir al menos una tarifa");
        }
        this.nombre = nombre.strip();
        this.cantidad = cantidad;
        this.precio = precio;
        this.tarifaIds.clear();
        this.tarifaIds.addAll(tarifaIds);
    }

    public boolean admite(Long tarifaId) {
        return tarifaIds.contains(tarifaId);
    }

    public void deactivate() {
        if (!activo) {
            throw new ConflictoException("El combo '%s' ya está inactivo".formatted(nombre));
        }
        activo = false;
    }

    public void activate() {
        if (activo) {
            throw new ConflictoException("El combo '%s' ya está activo".formatted(nombre));
        }
        activo = true;
    }
}
