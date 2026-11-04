package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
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

    /** 10^14: first value that no longer fits the 14 integer digits of compra_item.cantidad. */
    private static final BigDecimal CANTIDAD_MAXIMA = BigDecimal.TEN.pow(14);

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

    /** Set when this purchase is the correction of another one (which is voided). */
    @Column(name = "reemplaza_a")
    private Long reemplazaA;

    /**
     * What people see and say ("compra 12"). Unlike the id, an edit keeps it:
     * the replacement inherits the original's code.
     */
    @Column(nullable = false, updatable = false)
    private long codigo;

    /** Sum of the items' costs, kept in step by addItem; stored so lists never load the items. */
    @Column(name = "total_centavos", nullable = false)
    private long totalCentavos;

    @OneToMany(mappedBy = "compra", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<CompraItem> items = new ArrayList<>();

    /** A purchase loaded for the first time; {@code codigo} comes from the code sequence. */
    public static Compra nueva(long codigo, LocalDate fecha, String proveedor, OrigenCompra origen, Long registradaPor) {
        return new Compra(codigo, null, fecha, proveedor, origen, registradaPor);
    }

    /**
     * The edited version of {@code original}: same code, so for the user it is the same purchase.
     * The original must already be voided (it stays as history).
     */
    public static Compra reemplazoDe(Compra original, LocalDate fecha, String proveedor, OrigenCompra origen,
                                     Long registradaPor) {
        if (!original.isAnulada()) {
            throw new IllegalStateException("The original must be voided before it is replaced");
        }
        return new Compra(original.getCodigo(), original.getId(), fecha, proveedor, origen, registradaPor);
    }

    private Compra(long codigo, Long reemplazaA, LocalDate fecha, String proveedor, OrigenCompra origen,
                   Long registradaPor) {
        this.codigo = codigo;
        this.reemplazaA = reemplazaA;
        this.fecha = fecha;
        this.proveedor = (proveedor == null || proveedor.isBlank()) ? null : proveedor.strip();
        this.origen = origen;
        this.registradaPor = registradaPor;
    }

    /**
     * Adds a line entered in any purchase unit; the domain converts it to the
     * supply's base unit. Positive amounts are guaranteed by RegistrarCompra's validation.
     */
    public void addItem(Insumo insumo, BigDecimal cantidad, UnidadCompra unidad, long costoCentavos) {
        if (!insumo.isActivo()) {
            throw new DatoInvalidoException("El insumo '%s' está inactivo".formatted(insumo.getNombre()));
        }
        if (items.stream().anyMatch(i -> i.getInsumo().getId().equals(insumo.getId()))) {
            throw new DatoInvalidoException(
                    "El insumo '%s' aparece más de una vez en la compra".formatted(insumo.getNombre()));
        }
        BigDecimal enBase = unidad.aUnidadBase(cantidad, insumo.getUnidadBase());
        // The input fits numeric(18,4), but kg -> g multiplies by 1000 and may no longer fit.
        if (enBase.compareTo(CANTIDAD_MAXIMA) >= 0) {
            throw new DatoInvalidoException("La cantidad convertida a %s es demasiado grande"
                    .formatted(insumo.getUnidadBase()));
        }
        items.add(new CompraItem(this, insumo, enBase, costoCentavos));
        totalCentavos += costoCentavos;
    }

    public void anular() {
        if (anulada) {
            throw new ConflictoException("La compra ya estaba anulada");
        }
        anulada = true;
    }

    public List<CompraItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
