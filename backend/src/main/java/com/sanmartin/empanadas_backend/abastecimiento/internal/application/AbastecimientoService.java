package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.command.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraDetalle;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.CompraResumen;
import com.sanmartin.empanadas_backend.abastecimiento.internal.application.query.FiltrosCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CostoVigente;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Insumo;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadBase;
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
 * {@code @Validated}: parameter constraints are checked for every caller, not only REST.
 */
@Service
@Validated
@RequiredArgsConstructor
public class AbastecimientoService {

    private final InsumoRepository insumos;
    private final CompraRepository compras;
    private final Clock clock;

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

    @Transactional(readOnly = true)
    public List<Insumo> listarInsumos() {
        return insumos.findAllByActivoTrueOrderByNombreAsc();
    }

    @Transactional(readOnly = true)
    public List<Compra> listarCompras() {
        return compras.findAllByOrderByFechaDescIdDesc();
    }

    /** Rows per page when the caller does not say. */
    public static final int TAMANIO_PAGINA = 20;
    /** Upper bound: a bigger page is a load risk (a URL anyone can type), not a feature. */
    public static final int TAMANIO_PAGINA_MAXIMO = 100;

    /** One page of the purchases list, filtered and sorted in the database; items are not loaded. */
    @Transactional(readOnly = true)
    public Pagina<CompraResumen> listCompras(
            @NotNull FiltrosCompra filtros,
            @Min(value = 0, message = "La página no puede ser negativa") int pagina,
            @Min(value = 1, message = "El tamaño de página debe ser al menos 1")
            @Max(value = TAMANIO_PAGINA_MAXIMO, message = "El tamaño de página no puede superar " + TAMANIO_PAGINA_MAXIMO)
            int tamanio) {
        if (filtros.desde() != null && filtros.hasta() != null && filtros.desde().isAfter(filtros.hasta())) {
            throw new DatoInvalidoException("La fecha \"desde\" no puede ser posterior a \"hasta\"");
        }
        return Pagina.de(compras.search(filtros.anulada(), filtros.desde(), filtros.hasta(),
                PatronBusqueda.contiene(filtros.texto()), PageRequest.of(pagina, tamanio)));
    }

    /** Everything about one purchase, items included, for the detail dialog. */
    @Transactional(readOnly = true)
    public CompraDetalle getCompra(@NotNull Long compraId) {
        return compras.findWithItemsById(compraId)
                .map(CompraDetalle::de)
                .orElseThrow(() -> new NoEncontradoException("No existe la compra %d".formatted(compraId)));
    }

    @Transactional
    public Compra registrarCompra(@Valid RegistrarCompra cmd) {
        Map<Long, Insumo> bloqueados = lockInsumos(idsDe(cmd));
        Compra compra = Compra.nueva(compras.nextCodigo(), cmd.fecha(), cmd.proveedor(), cmd.origen(),
                cmd.registradaPor());
        addItems(compra, cmd, bloqueados);
        compras.saveAndFlush(compra);
        recalcularCostos(bloqueados.values());
        return compra;
    }

    @Transactional
    public void anularCompra(@NotNull Long compraId) {
        // Lock the purchase before checking "already voided": two simultaneous voids
        // must give 204 and 409, not 204 twice.
        Compra compra = lockCompra(compraId);
        Map<Long, Insumo> afectados = lockInsumos(idsDe(compra));

        compra.anular();
        compras.flush();
        recalcularCostos(afectados.values());
    }

    /**
     * "Edit" for the user, void + replace for the data: the original is voided and the
     * replacement registered in ONE transaction. If the replacement is invalid, the whole
     * transaction rolls back and the original stays valid.
     */
    @Transactional
    public Compra corregirCompra(@NotNull Long compraId, @Valid RegistrarCompra cmd) {
        Compra original = lockCompra(compraId);

        // Supplies of both versions: one that was removed in the correction must fall
        // back to its previous cost. Locked together, in id order (no deadlocks).
        Set<Long> ids = new TreeSet<>(idsDe(original));
        ids.addAll(idsDe(cmd));
        Map<Long, Insumo> bloqueados = lockInsumos(ids);

        original.anular();
        compras.flush();

        Compra reemplazo = Compra.reemplazoDe(original, cmd.fecha(), cmd.proveedor(), cmd.origen(),
                cmd.registradaPor());
        addItems(reemplazo, cmd, bloqueados);
        compras.saveAndFlush(reemplazo);

        recalcularCostos(bloqueados.values());
        return reemplazo;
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

    private static ConflictoException nombreDuplicado(String nombre) {
        return new ConflictoException("Ya existe un insumo llamado '%s'".formatted(nombre.strip()));
    }
}
