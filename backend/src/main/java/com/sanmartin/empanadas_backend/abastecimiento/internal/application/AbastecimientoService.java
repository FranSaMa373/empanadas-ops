package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CantidadInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.CompraAnulada;
import com.sanmartin.empanadas_backend.abastecimiento.CompraCorregida;
import com.sanmartin.empanadas_backend.abastecimiento.CompraRegistrada;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.command.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraDetalle;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraResumen;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.EstadoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.FiltrosCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.OrdenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CodigoCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CostoVigente;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Insumo;
import com.sanmartin.empanadas_backend.abastecimiento.MovimientosDeInsumos;
import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.CompraRepository;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.InsumoRepository;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import com.sanmartin.empanadas_backend.shared.persistence.Pagina;
import com.sanmartin.empanadas_backend.shared.persistence.PatronBusqueda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Use cases of the module. This is the only place that writes Insumo.costoUnitario,
 * always in the same transaction as the purchase change that caused it.
 * Purchase changes are published as events ({@link CompraRegistrada}, {@link CompraAnulada},
 * {@link CompraCorregida}) inside that same transaction, so a synchronous listener that fails
 * (the stock ledger) rolls the purchase back.
 * {@code @Validated}: parameter constraints are checked for every caller, not only REST.
 */
@Service
@Validated
@RequiredArgsConstructor
public class AbastecimientoService {

    private final InsumoRepository insumos;
    private final CompraRepository compras;
    private final MovimientosDeInsumos movimientosDeStock;
    private final Clock clock;
    private final ApplicationEventPublisher eventos;

    @Transactional
    public Insumo crearInsumo(@NotBlank(message = "El nombre es obligatorio") String nombre,
                              @NotNull(message = "Falta la unidad base") UnidadBase unidadBase) {
        if (insumos.existsByNombreIgnoreCase(nombre.strip())) {
            throw nombreDuplicado(nombre);
        }
        try {
            return insumos.saveAndFlush(new Insumo(nombre, unidadBase));
        } catch (DataIntegrityViolationException e) {
            // Two requests passed the exists check at the same time; the unique index stopped the second one.
            throw nombreDuplicado(nombre);
        }
    }

    /** {@code estado} null = {@link EstadoInsumo#ACTIVOS}: the purchase form only offers active supplies. */
    @Transactional(readOnly = true)
    public List<Insumo> listarInsumos(EstadoInsumo estado) {
        return insumos.findAllByActivo((estado == null ? EstadoInsumo.ACTIVOS : estado).comoActivo());
    }

    /**
     * Fixes a supply: the name always; the unit only while no purchase uses it and its stock never
     * moved. This is the authoritative rule; {@link UnidadesFijas} mirrors it for the screens.
     *
     * @param unidadBase null = keep the current unit
     * @param version    the version the client read; a different one means someone else changed it (409)
     */
    @Transactional
    public Insumo updateInsumo(@NotNull Long insumoId,
                               @NotBlank(message = "El nombre es obligatorio") String nombre,
                               UnidadBase unidadBase,
                               @NotNull(message = "Falta la versión") Long version) {
        // Locked: a purchase being registered for this supply at the same time cannot slip
        // past the "has purchases" check below (registrarCompra locks the same row).
        Insumo insumo = lockInsumo(insumoId);
        if (insumo.getVersion() != version) {
            throw new ConflictoException(EDICION_CONCURRENTE);
        }
        if (insumos.existsByNombreIgnoreCaseAndIdNot(nombre.strip(), insumoId)) {
            throw nombreDuplicado(nombre);
        }
        if (unidadBase != null && unidadBase != insumo.getUnidadBase()) {
            if (compras.existsItemByInsumoId(insumoId)) {
                throw new ConflictoException("No se puede cambiar la unidad de un insumo que ya tiene compras. "
                        + "Creá un insumo nuevo y desactivá este.");
            }
            // Stock is kept in the base unit too: 5000 g would silently become 5000 u.
            if (movimientosDeStock.tieneMovimientos(insumoId)) {
                throw new ConflictoException("No se puede cambiar la unidad de un insumo que ya tiene movimientos "
                        + "de stock. Creá un insumo nuevo y desactivá este.");
            }
            insumo.changeUnidadBase(unidadBase);
        }
        insumo.rename(nombre);
        try {
            return insumos.saveAndFlush(insumo);
        } catch (DataIntegrityViolationException e) {
            // Another request took the name between the check and the flush; the unique index stopped this one.
            throw nombreDuplicado(nombre);
        }
    }

    /** Soft delete: the supply keeps its history and cost, but is no longer offered or accepted in purchases. */
    @Transactional
    public void desactivarInsumo(@NotNull Long insumoId) {
        // TODO(productos): decide whether a supply used by an active recipe can be deactivated. Asking
        // productos from here would be a cycle; it would need a port defined here and implemented there.
        // Today the recipe detail flags the inactive supply and saving a recipe with it is rejected.
        lockInsumo(insumoId).deactivate();
    }

    @Transactional
    public void reactivarInsumo(@NotNull Long insumoId) {
        lockInsumo(insumoId).activate();
    }

    /** Rows per page when the caller does not say. */
    public static final int TAMANIO_PAGINA = 20;
    /** Upper bound: a bigger page is a load risk (a URL anyone can type), not a feature. */
    public static final int TAMANIO_PAGINA_MAXIMO = 100;

    /** One page of the purchases list, filtered and sorted in the database; items are not loaded. */
    @Transactional(readOnly = true)
    public Pagina<CompraResumen> listCompras(
            @NotNull FiltrosCompra filtros,
            @NotNull OrdenCompra orden,
            @Min(value = 0, message = "La página no puede ser negativa") int pagina,
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1")
            @Max(value = TAMANIO_PAGINA_MAXIMO, message = "El tamaño de página no puede superar " + TAMANIO_PAGINA_MAXIMO)
            int tamanio) {
        if (filtros.desde() != null && filtros.hasta() != null && filtros.desde().isAfter(filtros.hasta())) {
            throw new DatoInvalidoException("La fecha \"desde\" no puede ser posterior a \"hasta\"");
        }
        // A code ("CO-12", "12") is an exact lookup; any other text is the supplier/supply search.
        Long codigo = filtros.codigo().map(CodigoCompra::numero).orElse(null);
        String patron = codigo == null ? PatronBusqueda.contiene(filtros.texto()) : null;
        return Pagina.de(compras.search(filtros.anulada(), filtros.desde(), filtros.hasta(), codigo, patron,
                PageRequest.of(pagina, tamanio, orden.sort())));
    }

    /** Everything about one purchase, items included, for the detail dialog. */
    @Transactional(readOnly = true)
    public CompraDetalle getCompra(@NotNull Long compraId) {
        return compras.findWithItemsById(compraId)
                .map(CompraDetalle::de)
                .orElseThrow(() -> new NoEncontradoException("No existe la compra %d".formatted(compraId)));
    }

    @Transactional
    public CompraDetalle registrarCompra(@Valid RegistrarCompra cmd) {
        Map<Long, Insumo> bloqueados = lockInsumos(idsDe(cmd));
        Compra compra = Compra.nueva(compras.nextCodigo(), cmd.fecha(), cmd.proveedor(), cmd.origen(),
                cmd.registradaPor());
        addItems(compra, cmd, bloqueados);
        compras.saveAndFlush(compra);
        recalcularCostos(bloqueados.values());
        eventos.publishEvent(new CompraRegistrada(compra.getId(), codigoDe(compra), cmd.registradaPor(),
                cantidadesDe(compra)));
        return CompraDetalle.de(compra);
    }

    /** @param usuarioId who voids it: the stock movements it causes are attributed to them */
    @Transactional
    public void anularCompra(@NotNull Long compraId, @NotNull Long usuarioId) {
        // Lock the purchase before checking "already voided": two simultaneous voids
        // must give 204 and 409, not 204 twice.
        Compra compra = lockCompra(compraId);
        Map<Long, Insumo> afectados = lockInsumos(idsDe(compra));

        compra.anular();
        compras.flush();
        recalcularCostos(afectados.values());
        eventos.publishEvent(new CompraAnulada(compra.getId(), codigoDe(compra), usuarioId, cantidadesDe(compra)));
    }

    /**
     * "Edit" for the user, void + replace for the data: the original is voided and the
     * replacement registered in ONE transaction. If the replacement is invalid, the whole
     * transaction rolls back and the original stays valid.
     * An edit that changes nothing ({@link Compra#isSameAs}) voids and creates nothing: the
     * current purchase is returned as it is (same id).
     */
    @Transactional
    public CompraDetalle corregirCompra(@NotNull Long compraId, @Valid RegistrarCompra cmd) {
        Compra original = lockCompra(compraId);

        // Supplies of both versions: one that was removed in the correction must fall
        // back to its previous cost. Locked together, in id order (no deadlocks).
        Set<Long> ids = new TreeSet<>(idsDe(original));
        ids.addAll(idsDe(cmd));
        Map<Long, Insumo> bloqueados = lockInsumos(ids);

        if (!original.isAnulada() && original.isSameAs(propuesta(original, cmd, bloqueados))) {
            return CompraDetalle.de(original);
        }

        original.anular();
        compras.flush();

        Compra reemplazo = Compra.reemplazoDe(original, cmd.fecha(), cmd.proveedor(), cmd.origen(),
                cmd.registradaPor());
        addItems(reemplazo, cmd, bloqueados);
        compras.saveAndFlush(reemplazo);

        recalcularCostos(bloqueados.values());
        eventos.publishEvent(new CompraCorregida(reemplazo.getId(), codigoDe(reemplazo), cmd.registradaPor(),
                cantidadesDe(original), cantidadesDe(reemplazo)));
        return CompraDetalle.de(reemplazo);
    }

    /**
     * What the edit would register, only to compare it with the original. Transient on purpose:
     * it reuses the original's code (no nextCodigo, so no sequence value is consumed), it is never
     * saved, and nothing attached cascades to it (Insumo has no association back to items).
     * It goes through addItem, so it is normalised exactly like a real replacement.
     */
    private static Compra propuesta(Compra original, RegistrarCompra cmd, Map<Long, Insumo> bloqueados) {
        Compra propuesta = Compra.nueva(original.getCodigo(), cmd.fecha(), cmd.proveedor(), cmd.origen(),
                cmd.registradaPor());
        addItems(propuesta, cmd, bloqueados);
        return propuesta;
    }

    private Insumo lockInsumo(Long insumoId) {
        return insumos.lockByIds(List.of(insumoId)).stream().findFirst()
                .orElseThrow(() -> new NoEncontradoException("No existe el insumo %d".formatted(insumoId)));
    }

    private Compra lockCompra(Long compraId) {
        return compras.lockById(compraId)
                .orElseThrow(() -> new NoEncontradoException("No existe la compra %d".formatted(compraId)));
    }

    private Map<Long, Insumo> lockInsumos(Collection<Long> ids) {
        return insumos.lockByIds(ids).stream().collect(Collectors.toMap(Insumo::getId, Function.identity()));
    }

    private static List<Long> idsDe(RegistrarCompra cmd) {
        return cmd.lineas().stream().map(RegistrarCompra.Linea::insumoId).distinct().toList();
    }

    private static List<Long> idsDe(Compra compra) {
        return compra.getItems().stream().map(i -> i.getInsumo().getId()).toList();
    }

    /** The purchase's lines as events carry them: supply id and quantity in its base unit. */
    private static List<CantidadInsumo> cantidadesDe(Compra compra) {
        return compra.getItems().stream().map(i -> new CantidadInsumo(i.getInsumo().getId(), i.getCantidad())).toList();
    }

    private static String codigoDe(Compra compra) {
        return CodigoCompra.de(compra.getCodigo()).formato();
    }

    private static void addItems(Compra compra, RegistrarCompra cmd, Map<Long, Insumo> porId) {
        for (RegistrarCompra.Linea linea : cmd.lineas()) {
            Insumo insumo = porId.get(linea.insumoId());
            if (insumo == null) {
                throw new DatoInvalidoException("No existe el insumo %d".formatted(linea.insumoId()));
            }
            compra.addItem(insumo, linea.cantidad(), linea.unidad(), linea.costoCentavos());
        }
    }

    /** Rebuilds the cached cost from the purchase history (CostoVigente is the single rule). */
    private void recalcularCostos(Collection<Insumo> afectados) {
        Instant ahora = Instant.now(clock);
        for (Insumo insumo : afectados) {
            var costo = CostoVigente.de(compras.historialValido(insumo.getId()));
            insumo.updateCosto(costo.orElse(null), ahora);
        }
    }

    private static final String EDICION_CONCURRENTE =
            "Otra persona modificó estos datos al mismo tiempo. Volvé a intentarlo.";

    private static ConflictoException nombreDuplicado(String nombre) {
        return new ConflictoException("Ya existe un insumo llamado '%s'".formatted(nombre.strip()));
    }
}
