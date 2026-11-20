package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.time.LocalDate;

/**
 * One amount of a fixed cost and the date it applies from. Immutable: a wrong one is fixed by
 * adding another, so the history shows how each cost went up.
 */
@Getter
@Entity
@Table(name = "costo_fijo_monto")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CostoFijoMonto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Centavos, in the cost's own frequency. */
    @Column(name = "monto_centavos", nullable = false, updatable = false)
    private long monto;

    @Column(name = "vigente_desde", nullable = false, updatable = false)
    private LocalDate vigenteDesde;

    @CreatedDate
    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    CostoFijoMonto(long monto, LocalDate vigenteDesde) {
        this.monto = monto;
        this.vigenteDesde = vigenteDesde;
    }
}
