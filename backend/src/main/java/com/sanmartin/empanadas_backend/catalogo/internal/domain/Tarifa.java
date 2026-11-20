package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A price list. Every product uses the seeded "Común" tarifa unless another one is assigned
 * (all empanadas cost the same except a few, like lomo).
 * <p>
 * Only the unit has a price: the dozen is 12 units and the half dozen 6 ("la docena basica va a ser
 * precio de unidad por 12"). A cheaper dozen is a {@link Combo}.
 */
@Getter
@Entity
@Table(name = "tarifa")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tarifa extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    /** Centavos. Null only in the seeded Común until the owner sets it. */
    @Column(name = "precio_unidad")
    private Long precioUnidad;

    /** The default tarifa: seeded once, cannot be renamed or deactivated. */
    @Column(nullable = false)
    private boolean comun;

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private long version;

    public Tarifa(String nombre, Long precioUnidad) {
        this.nombre = normalizar(nombre);
        this.precioUnidad = validar(precioUnidad);
    }

    /** Uniqueness of the name needs the database and is checked by the service. */
    public void update(String nombre, Long precioUnidad) {
        String nuevo = normalizar(nombre);
        if (comun && !nuevo.equals(this.nombre)) {
            throw new ConflictoException("La tarifa '%s' no se puede renombrar".formatted(this.nombre));
        }
        this.nombre = nuevo;
        this.precioUnidad = validar(precioUnidad);
    }

    public Long precioMediaDocena() {
        return precioUnidad == null ? null : Math.multiplyExact(precioUnidad, 6);
    }

    public Long precioDocena() {
        return precioUnidad == null ? null : Math.multiplyExact(precioUnidad, 12);
    }

    public void deactivate() {
        if (comun) {
            throw new ConflictoException("La tarifa '%s' no se puede desactivar".formatted(nombre));
        }
        if (!activo) {
            throw new ConflictoException("La tarifa '%s' ya está inactiva".formatted(nombre));
        }
        activo = false;
    }

    public void activate() {
        if (activo) {
            throw new ConflictoException("La tarifa '%s' ya está activa".formatted(nombre));
        }
        activo = true;
    }

    private static Long validar(Long precio) {
        if (precio == null) {
            throw new DatoInvalidoException("El precio por unidad es obligatorio");
        }
        if (precio <= 0) {
            throw new DatoInvalidoException("El precio por unidad tiene que ser mayor a 0");
        }
        return precio;
    }

    private static String normalizar(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("El nombre es obligatorio");
        }
        return nombre.strip();
    }
}
