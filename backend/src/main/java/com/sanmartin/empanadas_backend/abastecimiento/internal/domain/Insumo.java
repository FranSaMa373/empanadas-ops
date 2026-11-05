package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Getter
@Entity
@Table(name = "insumo")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Insumo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_base", nullable = false)
    private UnidadBase unidadBase;

    @Column(name = "costo_unitario", precision = 18, scale = 6)
    private BigDecimal costoUnitario;

    @Column(name = "costo_actualizado_en")
    private Instant costoActualizadoEn;

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private long version;

    public Insumo(String nombre, UnidadBase unidadBase) {
        this.nombre = nombre.strip();
        this.unidadBase = Objects.requireNonNull(unidadBase);
    }

    /**
     * Fixes the name. Past purchases reference the supply by id, so they show the new name too
     * (expected: it is the same supply). Uniqueness needs the database and is checked by the service.
     */
    public void rename(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("El nombre es obligatorio");
        }
        this.nombre = nombre.strip();
    }

    /**
     * Changes the unit. Only valid while no purchase uses the supply (quantities are stored in the
     * base unit): that rule needs the purchase history and is checked by the service.
     */
    public void changeUnidadBase(UnidadBase nueva) {
        this.unidadBase = Objects.requireNonNull(nueva);
    }

    /** Soft delete: an inactive supply keeps its history but cannot be bought (see Compra.addItem). */
    public void deactivate() {
        if (!activo) {
            throw new ConflictoException("El insumo '%s' ya está inactivo".formatted(nombre));
        }
        activo = false;
    }

    public void activate() {
        if (activo) {
            throw new ConflictoException("El insumo '%s' ya está activo".formatted(nombre));
        }
        activo = true;
    }

    /** Only touches the timestamp when the value actually changes. */
    public void updateCosto(BigDecimal nuevo, Instant ahora) {
        boolean igual = (nuevo == null) ? costoUnitario == null
                : costoUnitario != null && costoUnitario.compareTo(nuevo) == 0;
        if (igual) {
            return;
        }
        this.costoUnitario = nuevo;
        this.costoActualizadoEn = (nuevo == null) ? null : ahora;
    }
}
