package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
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
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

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

    /**
     * Whether {@code otra} says exactly what this purchase says: same date, same supplier
     * (both normalised by the constructor) and the same set of items, in any order. Items match
     * by supply, quantity in the base unit (compareTo, so 1000 and 1000.0000 are equal) and cost.
     * Not {@code equals}: entities keep identity equality; this is a content comparison used to
     * detect an edit without changes. Origin, author and code are not content.
     */
    public boolean isSameAs(Compra otra) {
        if (!fecha.equals(otra.fecha) || !Objects.equals(proveedor, otra.proveedor)) {
            return false;
        }
        Map<Long, ContenidoItem> mios = contenidoPorInsumo();
        Map<Long, ContenidoItem> suyos = otra.contenidoPorInsumo();
        return mios.size() == suyos.size()
                && mios.entrySet().stream().allMatch(e -> e.getValue().isSameAs(suyos.get(e.getKey())));
    }

    /** The items keyed by supply id (a supply appears at most once per purchase, see addItem). */
    private Map<Long, ContenidoItem> contenidoPorInsumo() {
        return items.stream().collect(Collectors.toMap(
                i -> i.getInsumo().getId(),
                i -> new ContenidoItem(i.getCantidad(), i.getCostoCentavos())));
    }

    /** What an item says, without its identity: the value compared by {@link Compra#isSameAs}. */
    private record ContenidoItem(BigDecimal cantidad, long costoCentavos) {

        boolean isSameAs(ContenidoItem otro) {
            return otro != null && cantidad.compareTo(otro.cantidad) == 0 && costoCentavos == otro.costoCentavos;
        }
    }

    public List<CompraItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
