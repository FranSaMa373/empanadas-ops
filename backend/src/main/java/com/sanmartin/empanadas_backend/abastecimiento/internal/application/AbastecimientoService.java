package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.*;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.CompraRepository;
import com.sanmartin.empanadas_backend.abastecimiento.internal.infrastructure.persistence.InsumoRepository;
import com.sanmartin.empanadas_backend.shared.ClockConfig;
import com.sanmartin.empanadas_backend.shared.ConflictoException;
import com.sanmartin.empanadas_backend.shared.DatoInvalidoException;
import com.sanmartin.empanadas_backend.shared.NoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Use cases of the module. This is the only place that writes Insumo.costoUnitario,
 * always in the same transaction as the purchase change that caused it.
 */
@Service
@RequiredArgsConstructor
public class AbastecimientoService {

    private final InsumoRepository insumos;
    private final CompraRepository compras;
    private final Clock clock;

    @Transactional
    public Insumo crearInsumo(String nombre, UnidadBase unidadBase) {
        if (nombre == null || nombre.isBlank()) {
            throw new DatoInvalidoException("El nombre es obligatorio");
        }
        if (insumos.existsByNombreIgnoreCase(nombre.strip())) {
            throw new ConflictoException("Ya existe un insumo llamado '%s'".formatted(nombre.strip()));
        }
        return insumos.save(new Insumo(nombre, unidadBase));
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
    public Compra registrarCompra(RegistrarCompra cmd) {
        if (cmd.lineas() == null || cmd.lineas().isEmpty()) {
            throw new DatoInvalidoException("La compra debe tener al menos un ítem");
        }
        if (cmd.fecha().isAfter(LocalDate.now(clock.withZone(ClockConfig.ZONA_NEGOCIO)))) {
            throw new DatoInvalidoException("La fecha de la compra no puede ser futura");
        }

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
    public void anularCompra(Long compraId) {
        Compra compra = compras.findById(compraId)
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
}
