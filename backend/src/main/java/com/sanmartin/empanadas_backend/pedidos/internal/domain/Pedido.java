package com.sanmartin.empanadas_backend.pedidos.internal.domain;

import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.persistence.Auditable;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * An order taken at the counter (S4, S9). Its prices, combos and totals are frozen when it is taken
 * (D3); only its states move. Preparation and payment are two separate states: it can be paid at
 * any point of the preparation. Every transition checks the current state; the service runs them
 * with the order row locked (SELECT … FOR UPDATE), so two counters pressing at once go one after
 * the other and the second sees the first's result.
 */
@Getter
@Entity
@Table(name = "pedido")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pedido extends Auditable {

    static final int NOMBRE_MAXIMO = 60;
    static final int TELEFONO_MAXIMO = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero_del_dia", nullable = false, updatable = false)
    private int numeroDelDia;

    /** Business day it was taken (D1). */
    @Column(nullable = false, updatable = false)
    private LocalDate fecha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private CanalPedido canal;

    /** null = Mostrador */
    @Column(name = "retira_a", updatable = false)
    private LocalTime retiraA;

    @Column(updatable = false)
    private String nombre;

    @Column(updatable = false)
    private String telefono;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPedido estado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPago pago;

    @Enumerated(EnumType.STRING)
    @Column(name = "medio_pago")
    private MedioPago medioPago;

    @Column(name = "total_centavos", nullable = false, updatable = false)
    private long total;

    @Column(name = "total_por_unidad_centavos", nullable = false, updatable = false)
    private long totalPorUnidad;

    @Column(name = "usar_combos", nullable = false, updatable = false)
    private boolean usarCombos;

    @Getter(AccessLevel.NONE)
    @Column(name = "avisos_stock", nullable = false)
    private String[] avisosStock = new String[0];

    @Column(name = "impreso_en")
    private Instant impresoEn;

    @Column(name = "cobrado_en")
    private Instant cobradoEn;

    @Column(name = "retirado_en")
    private Instant retiradoEn;

    @Column(name = "cancelado_en")
    private Instant canceladoEn;

    /** usuario id */
    @Column(name = "creado_por", nullable = false, updatable = false)
    private Long creadoPor;

    @Getter(AccessLevel.NONE)
    @BatchSize(size = 100)
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "pedido_id", nullable = false, updatable = false)
    @OrderBy("id")
    private List<PedidoLinea> lineas = new ArrayList<>();

    @Getter(AccessLevel.NONE)
    @BatchSize(size = 100)
    @ElementCollection
    @CollectionTable(name = "pedido_combo", joinColumns = @JoinColumn(name = "pedido_id"))
    @OrderBy("comboId")
    private List<ComboDelPedido> combos = new ArrayList<>();

    @Version
    private long version;

    /**
     * A new order in TOMADO, waiting in the print queue.
     *
     * @param retiraA        null = Mostrador; the slot is validated by {@link HorarioJornada}
     * @param nombre         optional; blank = none
     * @param telefono       optional; blank = none
     * @param lineas         one per product, at least one empanada
     * @param total          what to charge, centavos
     * @param totalPorUnidad what it would cost with no combo
     * @param creadoPor      usuario id
     */
    public static Pedido tomar(LocalDate fecha, int numeroDelDia, LocalTime retiraA, String nombre, String telefono,
                               boolean usarCombos, List<LineaNueva> lineas, long total, long totalPorUnidad,
                               List<ComboDelPedido> combos, Long creadoPor) {
        Pedido p = new Pedido();
        p.fecha = fecha;
        p.numeroDelDia = numeroDelDia;
        p.canal = CanalPedido.MANUAL;
        p.retiraA = retiraA;
        p.nombre = opcional(nombre, NOMBRE_MAXIMO, "El nombre puede tener hasta %d caracteres");
        p.telefono = opcional(telefono, TELEFONO_MAXIMO, "El teléfono puede tener hasta %d caracteres");
        p.usarCombos = usarCombos;
        p.lineas.addAll(validarLineas(lineas));
        p.total = total;
        p.totalPorUnidad = totalPorUnidad;
        p.combos.addAll(combos);
        p.estado = EstadoPedido.TOMADO;
        p.pago = EstadoPago.SIN_PAGAR;
        p.creadoPor = creadoPor;
        return p;
    }

    private static List<PedidoLinea> validarLineas(List<LineaNueva> lineas) {
        Set<Long> productos = new HashSet<>();
        List<PedidoLinea> validas = new ArrayList<>();
        for (LineaNueva l : lineas) {
            if (l.horno() < 0 || l.frita() < 0) {
                throw new DatoInvalidoException("Las cantidades no pueden ser negativas");
            }
            if (l.horno() + l.frita() == 0) {
                continue;
            }
            if (!productos.add(l.productoId())) {
                throw new DatoInvalidoException("El producto %s está repetido en el pedido".formatted(l.nombre()));
            }
            validas.add(new PedidoLinea(l));
        }
        if (validas.isEmpty()) {
            throw new DatoInvalidoException("El pedido no tiene empanadas");
        }
        return validas;
    }

    private static String opcional(String texto, int maximo, String mensaje) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpio = texto.strip();
        if (limpio.length() > maximo) {
            throw new DatoInvalidoException(mensaje.formatted(maximo));
        }
        return limpio;
    }

    // ---------- transitions (S4) ----------

    /**
     * The comanda came out of the printer (S6): TOMADO → EN_PREPARACION. Printing again (a reprint,
     * or two counters printing the same queue) changes nothing.
     *
     * @return true only the first time: that is when its empanadas must leave stock
     */
    public boolean marcarImpreso(Instant ahora) {
        noCancelado();
        if (estado != EstadoPedido.TOMADO) {
            return false;
        }
        estado = EstadoPedido.EN_PREPARACION;
        impresoEn = ahora;
        return true;
    }

    /** What the stock said when its empanadas left (S3): never blocking, kept to show. */
    public void registrarAvisosStock(List<String> avisos) {
        this.avisosStock = avisos.toArray(String[]::new);
    }

    /** Ready at the counter: EN_PREPARACION → PARA_RETIRAR. */
    public void listo() {
        noCancelado();
        noRetirado();
        if (estado == EstadoPedido.PARA_RETIRAR) {
            throw conflicto("ya está para retirar");
        }
        impreso();
        estado = EstadoPedido.PARA_RETIRAR;
    }

    /** The customer took it: from EN_PREPARACION (skipping "Listo") or PARA_RETIRAR. */
    public void retirar(Instant ahora) {
        noCancelado();
        noRetirado();
        impreso();
        estado = EstadoPedido.RETIRADO;
        retiradoEn = ahora;
    }

    /** Paid (S4), at any point of the preparation. */
    public void cobrar(MedioPago medio, Instant ahora) {
        noCancelado();
        if (medio == null) {
            throw new DatoInvalidoException("Elegí cómo pagó: Mercado Pago o efectivo");
        }
        if (pago == EstadoPago.PAGADO) {
            throw conflicto("ya está cobrado");
        }
        pago = EstadoPago.PAGADO;
        medioPago = medio;
        cobradoEn = ahora;
    }

    /** A payment recorded by mistake (wrong order or method). */
    public void anularCobro() {
        noCancelado();
        if (pago != EstadoPago.PAGADO) {
            throw conflicto("no está cobrado");
        }
        pago = EstadoPago.SIN_PAGAR;
        medioPago = null;
        cobradoEn = null;
    }

    /**
     * A mistake (D2): any state before RETIRADO. A paid order is not cancelled: its payment is
     * annulled first, so the cash close never counts money of a cancelled order.
     *
     * @return true when its empanadas had left stock (it was printed) and must come back
     */
    public boolean cancelar(Instant ahora) {
        noCancelado();
        noRetirado();
        if (pago == EstadoPago.PAGADO) {
            throw conflicto("está cobrado: primero anulá el cobro");
        }
        estado = EstadoPedido.CANCELADO;
        canceladoEn = ahora;
        return impresoEn != null;
    }

    private void noCancelado() {
        if (estado == EstadoPedido.CANCELADO) {
            throw conflicto("está cancelado");
        }
    }

    private void noRetirado() {
        if (estado == EstadoPedido.RETIRADO) {
            throw conflicto("ya fue retirado");
        }
    }

    private void impreso() {
        if (estado == EstadoPedido.TOMADO) {
            throw conflicto("todavía no se imprimió");
        }
    }

    private ConflictoException conflicto(String que) {
        return new ConflictoException("El pedido N° %d %s".formatted(numeroDelDia, que));
    }

    // ---------- reading ----------

    public List<PedidoLinea> getLineas() {
        return List.copyOf(lineas);
    }

    public List<ComboDelPedido> getCombos() {
        return List.copyOf(combos);
    }

    public List<String> getAvisosStock() {
        return avisosStock == null ? List.of() : List.of(avisosStock);
    }

    public int horno() {
        return lineas.stream().mapToInt(PedidoLinea::getHorno).sum();
    }

    public int fritas() {
        return lineas.stream().mapToInt(PedidoLinea::getFrita).sum();
    }

    public int cantidadEmpanadas() {
        return horno() + fritas();
    }
}
