package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Something the shop pays whether it sells or not (rent, electricity, a salary), with the
 * frequency it is paid in and its amount history. It never exists without an amount: it is created
 * with the first one.
 */
@Getter
@Entity
@Table(name = "costo_fijo")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CostoFijo extends Auditable {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String concepto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CategoriaCosto categoria;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Frecuencia frecuencia;

    @Getter(AccessLevel.NONE)
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "costo_fijo_id", nullable = false, updatable = false)
    private List<CostoFijoMonto> montos = new ArrayList<>();

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private long version;

    /**
     * @param vigenteDesde null = today
     * @param hoy          today in the shop's zone; amounts cannot start in the future
     */
    public CostoFijo(String concepto, CategoriaCosto categoria, Frecuencia frecuencia, Long monto,
                     LocalDate vigenteDesde, LocalDate hoy) {
        update(concepto, categoria, frecuencia);
        agregarMonto(monto, vigenteDesde, hoy);
    }

    /** Rename, recategorize or change the frequency; amounts change only through {@link #agregarMonto}. */
    public void update(String concepto, CategoriaCosto categoria, Frecuencia frecuencia) {
        if (concepto == null || concepto.isBlank()) {
            throw new DatoInvalidoException("El concepto es obligatorio");
        }
        if (categoria == null) {
            throw new DatoInvalidoException("La categoría es obligatoria");
        }
        if (frecuencia == null) {
            throw new DatoInvalidoException("La frecuencia es obligatoria");
        }
        this.concepto = concepto.strip();
        this.categoria = categoria;
        this.frecuencia = frecuencia;
    }

    /**
     * Adds an amount to the history. A date before the current one is allowed (a late correction)
     * and does not replace it.
     *
     * @param vigenteDesde null = today
     */
    public CostoFijoMonto agregarMonto(Long monto, LocalDate vigenteDesde, LocalDate hoy) {
        if (monto == null) {
            throw new DatoInvalidoException("El monto es obligatorio");
        }
        if (monto <= 0) {
            throw new DatoInvalidoException("El monto tiene que ser mayor a 0");
        }
        LocalDate desde = vigenteDesde == null ? hoy : vigenteDesde;
        if (desde.isAfter(hoy)) {
            throw new DatoInvalidoException("La fecha del monto no puede ser futura");
        }
        if (montos.stream().anyMatch(m -> m.getVigenteDesde().equals(desde))) {
            throw montoDuplicado(desde);
        }
        CostoFijoMonto nuevo = new CostoFijoMonto(monto, desde);
        montos.add(nuevo);
        return nuevo;
    }

    /** The latest amount dated up to {@code fecha}. */
    public CostoFijoMonto montoVigente(LocalDate fecha) {
        return montos.stream()
                .filter(m -> !m.getVigenteDesde().isAfter(fecha))
                .max(Comparator.comparing(CostoFijoMonto::getVigenteDesde))
                .orElseThrow(() -> new IllegalStateException("El costo fijo %d no tiene monto al %s".formatted(id, fecha)));
    }

    /** What the current amount means per year, week and month. */
    public TotalFijo totalVigente(LocalDate hoy) {
        return TotalFijo.de(montoVigente(hoy).getMonto(), frecuencia);
    }

    /** Newest first. */
    public List<CostoFijoMonto> historial() {
        return montos.stream().sorted(Comparator.comparing(CostoFijoMonto::getVigenteDesde).reversed()).toList();
    }

    public void deactivate() {
        if (!activo) {
            throw new ConflictoException("El costo fijo '%s' ya está inactivo".formatted(concepto));
        }
        activo = false;
    }

    public void activate() {
        if (activo) {
            throw new ConflictoException("El costo fijo '%s' ya está activo".formatted(concepto));
        }
        activo = true;
    }

    /** Also raised by the service when the unique index stops a concurrent duplicate. */
    public ConflictoException montoDuplicado(LocalDate desde) {
        return new ConflictoException("'%s' ya tiene un monto desde el %s: cargá otra fecha"
                .formatted(concepto, desde.format(FECHA)));
    }
}
