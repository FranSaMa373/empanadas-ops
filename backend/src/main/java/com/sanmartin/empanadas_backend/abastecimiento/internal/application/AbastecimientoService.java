package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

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
        List<Long> ids = cmd.lineas().stream().map(RegistrarCompra.Linea::insumoId).distinct().toList();
        Map<Long, Insumo> porId = insumos.bloquear(ids).stream()
                .collect(Collectors.toMap(Insumo::getId, Function.identity()));

        Compra compra = new Compra(cmd.fecha(), cmd.proveedor(), cmd.origen(), cmd.registradaPor());
        for (RegistrarCompra.Linea linea : cmd.lineas()) {
            Insumo insumo = porId.get(linea.insumoId());
            if (insumo == null) {
                throw new DatoInvalidoException("No existe el insumo %d".formatted(linea.insumoId()));
            }
            compra.agregarItem(insumo, linea.cantidad(), linea.unidad(), linea.costoCentavos());
        }

        compras.saveAndFlush(compra);
        recalcularCostos(porId.values());
        return compra;
    }

    @Transactional
    public void anularCompra(@NotNull Long compraId) {
        // Lock the purchase before checking "already voided": two simultaneous voids
        // must give 204 and 409, not 204 twice.
        Compra compra = compras.bloquear(compraId)
                .orElseThrow(() -> new NoEncontradoException("No existe la compra %d".formatted(compraId)));
        List<Long> ids = compra.getItems().stream().map(i -> i.getInsumo().getId()).toList();
        List<Insumo> afectados = insumos.bloquear(ids);

        compra.anular();
        compras.flush();
        recalcularCostos(afectados);
    }

    /** Rebuilds the cached cost from the purchase history (CostoVigente is the single rule). */
    private void recalcularCostos(Collection<Insumo> afectados) {
        Instant ahora = Instant.now(clock);
        for (Insumo insumo : afectados) {
            var costo = CostoVigente.de(compras.historialValido(insumo.getId()));
            insumo.actualizarCosto(costo.orElse(null), ahora);
        }
    }

    private static ConflictoException nombreDuplicado(String nombre) {
        return new ConflictoException("Ya existe un insumo llamado '%s'".formatted(nombre.strip()));
    }
}
