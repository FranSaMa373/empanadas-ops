package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.internal.application.command.RegistrarCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CostoVigente;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Insumo;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadBase;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.CompraRepository;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.InsumoRepository;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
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

    @Transactional
    public Compra registrarCompra(@Valid RegistrarCompra cmd) {
        Map<Long, Insumo> bloqueados = bloquearInsumos(idsDe(cmd));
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
        Compra compra = bloquearCompra(compraId);
        Map<Long, Insumo> afectados = bloquearInsumos(idsDe(compra));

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
        Compra original = bloquearCompra(compraId);

        // Supplies of both versions: one that was removed in the correction must fall
        // back to its previous cost. Locked together, in id order (no deadlocks).
        Set<Long> ids = new TreeSet<>(idsDe(original));
        ids.addAll(idsDe(cmd));
        Map<Long, Insumo> bloqueados = bloquearInsumos(ids);

        original.anular();
        compras.flush();

        Compra reemplazo = Compra.reemplazoDe(original, cmd.fecha(), cmd.proveedor(), cmd.origen(),
                cmd.registradaPor());
        addItems(reemplazo, cmd, bloqueados);
        compras.saveAndFlush(reemplazo);

        recalcularCostos(bloqueados.values());
        return reemplazo;
    }

    private Compra bloquearCompra(Long compraId) {
        return compras.bloquear(compraId)
                .orElseThrow(() -> new NoEncontradoException("No existe la compra %d".formatted(compraId)));
    }

    private Map<Long, Insumo> bloquearInsumos(Collection<Long> ids) {
        return insumos.bloquear(ids).stream().collect(Collectors.toMap(Insumo::getId, Function.identity()));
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
