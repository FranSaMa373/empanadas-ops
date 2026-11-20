package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.time.LocalDate;

/**
 * The cash close of a business day (S7): what the paid orders say should be in Mercado Pago and in
 * cash, what the owner counted, and the difference (counted − expected; negative = missing).
 * Immutable: a day closes once.
 */
@Getter
@Entity
@Table(name = "cierre_caja")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CierreCaja {

    static final int NOTA_MAXIMA = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private LocalDate fecha;

    @Column(name = "esperado_mp", nullable = false, updatable = false)
    private long esperadoMp;

    @Column(name = "esperado_efectivo", nullable = false, updatable = false)
    private long esperadoEfectivo;

    @Column(name = "contado_mp", nullable = false, updatable = false)
    private long contadoMp;

    @Column(name = "contado_efectivo", nullable = false, updatable = false)
    private long contadoEfectivo;

    @Column(name = "diferencia_mp", nullable = false, updatable = false)
    private long diferenciaMp;

    @Column(name = "diferencia_efectivo", nullable = false, updatable = false)
    private long diferenciaEfectivo;

    @Column(updatable = false)
    private String nota;

    /** usuario id */
    @Column(name = "cerrado_por", nullable = false, updatable = false)
    private Long cerradoPor;

    @CreatedDate
    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    /** Amounts in centavos; the expected ones come from the paid orders of {@code fecha}. */
    public CierreCaja(LocalDate fecha, long esperadoMp, long esperadoEfectivo, Long contadoMp, Long contadoEfectivo,
                      String nota, Long cerradoPor) {
        if (contadoMp == null || contadoEfectivo == null) {
            throw new DatoInvalidoException("Faltan los montos contados");
        }
        if (contadoMp < 0 || contadoEfectivo < 0) {
            throw new DatoInvalidoException("Los montos contados no pueden ser negativos");
        }
        this.fecha = fecha;
        this.esperadoMp = esperadoMp;
        this.esperadoEfectivo = esperadoEfectivo;
        this.contadoMp = contadoMp;
        this.contadoEfectivo = contadoEfectivo;
        this.diferenciaMp = contadoMp - esperadoMp;
        this.diferenciaEfectivo = contadoEfectivo - esperadoEfectivo;
        this.nota = notaLimpia(nota);
        this.cerradoPor = cerradoPor;
    }

    private static String notaLimpia(String nota) {
        if (nota == null || nota.isBlank()) {
            return null;
        }
        String limpia = nota.strip();
        if (limpia.length() > NOTA_MAXIMA) {
            throw new DatoInvalidoException("La nota puede tener hasta %d caracteres".formatted(NOTA_MAXIMA));
        }
        return limpia;
    }

    public long diferenciaTotal() {
        return diferenciaMp + diferenciaEfectivo;
    }
}
