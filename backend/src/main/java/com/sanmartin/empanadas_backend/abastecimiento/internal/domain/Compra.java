package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.shared.Auditable;
import com.sanmartin.empanadas_backend.shared.ConflictoException;
import com.sanmartin.empanadas_backend.shared.DatoInvalidoException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A purchase ticket. Immutable once registered: it can only be voided. */
@Getter
@Entity
@Table(name = "compra")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Compra extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** When it was bought; creadoEn is when it was loaded into the system. */
    @Column(nullable = false)
    private LocalDate fecha;

    private String proveedor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrigenCompra origen;

    @Column(nullable = false)
    private boolean anulada;

    @Column(name = "registrada_por", nullable = false)
    private Long registradaPor;

    @OneToMany(mappedBy = "compra", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<CompraItem> items = new ArrayList<>();

    public Compra(LocalDate fecha, String proveedor, OrigenCompra origen, Long registradaPor) {
        this.fecha = fecha;
        this.proveedor = (proveedor == null || proveedor.isBlank()) ? null : proveedor.strip();
        this.origen = origen;
        this.registradaPor = registradaPor;
    }

    /**
     * Adds a line entered in any purchase unit; the domain converts it to the
     * supply's base unit, so the REST screen and a future chatbot share this rule.
     */
    public void agregarItem(Insumo insumo, BigDecimal cantidad, UnidadCompra unidad, long costoCentavos) {
        if (!insumo.isActivo()) {
            throw new DatoInvalidoException("El insumo '%s' está inactivo".formatted(insumo.getNombre()));
        }
        if (cantidad.signum() <= 0) {
            throw new DatoInvalidoException("La cantidad debe ser mayor a cero");
        }
        if (costoCentavos <= 0) {
            throw new DatoInvalidoException("El costo debe ser mayor a cero");
        }
        if (items.stream().anyMatch(i -> i.getInsumo().getId().equals(insumo.getId()))) {
            throw new DatoInvalidoException(
                    "El insumo '%s' aparece más de una vez en la compra".formatted(insumo.getNombre()));
        }
        BigDecimal enBase = unidad.aUnidadBase(cantidad, insumo.getUnidadBase());
        items.add(new CompraItem(this, insumo, enBase, costoCentavos));
    }

    public void anular() {
        if (anulada) {
            throw new ConflictoException("La compra ya estaba anulada");
        }
        anulada = true;
    }

    public long totalCentavos() {
        return items.stream().mapToLong(CompraItem::getCostoCentavos).sum();
    }

    public List<CompraItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
