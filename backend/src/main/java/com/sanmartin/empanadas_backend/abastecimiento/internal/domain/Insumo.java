package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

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

    /** Only touches the timestamp when the value actually changes. */
    public void actualizarCosto(BigDecimal nuevo, Instant ahora) {
        boolean igual = (nuevo == null) ? costoUnitario == null
                : costoUnitario != null && costoUnitario.compareTo(nuevo) == 0;
        if (igual) {
            return;
        }
        this.costoUnitario = nuevo;
        this.costoActualizadoEn = (nuevo == null) ? null : ahora;
    }
}
