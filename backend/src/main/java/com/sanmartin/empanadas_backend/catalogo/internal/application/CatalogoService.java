package com.sanmartin.empanadas_backend.catalogo.internal.application;

import com.sanmartin.empanadas_backend.catalogo.internal.application.command.GuardarCombo;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.ComboVista;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.TarifaDeProducto;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.TarifaVista;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.AsignacionTarifa;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.Combo;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.Tarifa;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.AsignacionTarifaRepository;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.ComboRepository;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.TarifaRepository;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tarifas, the tarifa of each product and combos; their margins and prices are in
 * {@link PreciosCatalogoService}.
 * Lists are not paginated: a shop has a handful of tarifas and combos and a few dozen products.
 */
@Service
@Validated
@RequiredArgsConstructor
public class CatalogoService {

    static final String EDICION_CONCURRENTE = "Alguien más lo modificó mientras lo editabas. Recargá y volvé a intentar.";

    private final TarifaRepository tarifas;
    private final AsignacionTarifaRepository asignaciones;
    private final ComboRepository combos;
    private final RecetasProductos productos;
    private final TarifasDeProductos tarifasDeProductos;

    // ---------- tarifas ----------

    @Transactional(readOnly = true)
    public List<TarifaVista> listTarifas() {
        return tarifas.findAllOrdenadas().stream().map(CatalogoService::vistaDe).toList();
    }

    @Transactional
    public TarifaVista crearTarifa(@NotBlank(message = "El nombre es obligatorio") String nombre, Long precioUnidad) {
        if (tarifas.existsByNombreIgnoreCase(nombre.strip())) {
            throw tarifaDuplicada(nombre);
        }
        return vistaDe(guardar(new Tarifa(nombre, precioUnidad), nombre));
    }

    @Transactional
    public TarifaVista updateTarifa(@NotNull Long tarifaId,
                                    @NotBlank(message = "El nombre es obligatorio") String nombre,
                                    Long precioUnidad,
                                    @NotNull(message = "Falta la versión") Long version) {
        Tarifa tarifa = cargarTarifa(tarifaId);
        if (tarifa.getVersion() != version) {
            throw new ConflictoException(EDICION_CONCURRENTE);
        }
        if (tarifas.existsByNombreIgnoreCaseAndIdNot(nombre.strip(), tarifaId)) {
            throw tarifaDuplicada(nombre);
        }
        tarifa.update(nombre, precioUnidad);
        return vistaDe(guardar(tarifa, nombre));
    }

    /** A tarifa in use by a product or an active combo cannot go: they would be left without price. */
    @Transactional
    public void desactivarTarifa(@NotNull Long tarifaId) {
        Tarifa tarifa = cargarTarifa(tarifaId);
        long usos = asignaciones.countByTarifaId(tarifaId);
        if (usos > 0) {
            throw new ConflictoException("La tarifa '%s' la usa%s %d producto%s: pasalos a otra tarifa antes de desactivarla"
                    .formatted(tarifa.getNombre(), usos == 1 ? "" : "n", usos, usos == 1 ? "" : "s"));
        }
        long enCombos = combos.countActivosQueAdmiten(tarifaId);
        if (enCombos > 0) {
            throw new ConflictoException("La tarifa '%s' está en %d combo%s activo%s: sacala de ahí antes de desactivarla"
                    .formatted(tarifa.getNombre(), enCombos, enCombos == 1 ? "" : "s", enCombos == 1 ? "" : "s"));
        }
        tarifa.deactivate();
    }

    @Transactional
    public void reactivarTarifa(@NotNull Long tarifaId) {
        cargarTarifa(tarifaId).activate();
    }

    // ---------- tarifa of a product ----------

    @Transactional(readOnly = true)
    public TarifaDeProducto tarifaDe(@NotNull Long productoId) {
        exigirProducto(productoId);
        Tarifa tarifa = asignaciones.findById(productoId)
                .map(a -> cargarTarifa(a.getTarifaId()))
                .orElseGet(tarifas::findComun);
        return new TarifaDeProducto(productoId, tarifa.getId(), tarifa.getNombre());
    }

    /** Común = no row, so a product goes back to the default by deleting its assignment. */
    @Transactional
    public TarifaDeProducto asignarTarifa(@NotNull Long productoId, @NotNull(message = "Falta la tarifa") Long tarifaId) {
        exigirProducto(productoId);
        Tarifa tarifa = tarifas.findById(tarifaId)
                .orElseThrow(() -> new DatoInvalidoException("No existe la tarifa %d".formatted(tarifaId)));
        if (!tarifa.isActivo()) {
            throw new ConflictoException("La tarifa '%s' está inactiva".formatted(tarifa.getNombre()));
        }
        if (tarifa.isComun()) {
            asignaciones.findById(productoId).ifPresent(asignaciones::delete);
        } else {
            asignaciones.findById(productoId).ifPresentOrElse(
                    a -> a.reassign(tarifaId),
                    () -> asignaciones.save(new AsignacionTarifa(productoId, tarifaId)));
        }
        return new TarifaDeProducto(productoId, tarifa.getId(), tarifa.getNombre());
    }

    // ---------- combos ----------

    @Transactional(readOnly = true)
    public List<ComboVista> listCombos() {
        Map<Long, Tarifa> porId = tarifasPorId();
        return combos.findAllConTarifas().stream().map(c -> vistaDe(c, porId)).toList();
    }

    @Transactional
    public ComboVista crearCombo(@Valid @NotNull GuardarCombo cmd) {
        Set<Long> tarifaIds = exigirTarifasActivas(cmd.tarifaIds());
        if (cmd.nombre() != null && combos.existsByNombreIgnoreCase(cmd.nombre().strip())) {
            throw comboDuplicado(cmd.nombre());
        }
        Combo combo = new Combo(cmd.nombre(), cmd.cantidad(), cmd.precio(), tarifaIds, cmd.dias());
        return vistaDe(guardar(combo), tarifasPorId());
    }

    @Transactional
    public ComboVista updateCombo(@NotNull Long comboId, @Valid @NotNull GuardarCombo cmd,
                                  @NotNull(message = "Falta la versión") Long version) {
        Combo combo = cargarCombo(comboId);
        if (combo.getVersion() != version) {
            throw new ConflictoException(EDICION_CONCURRENTE);
        }
        Set<Long> tarifaIds = exigirTarifasActivas(cmd.tarifaIds());
        if (cmd.nombre() != null && combos.existsByNombreIgnoreCaseAndIdNot(cmd.nombre().strip(), comboId)) {
            throw comboDuplicado(cmd.nombre());
        }
        combo.update(cmd.nombre(), cmd.cantidad(), cmd.precio(), tarifaIds, cmd.dias());
        return vistaDe(guardar(combo), tarifasPorId());
    }

    @Transactional
    public void desactivarCombo(@NotNull Long comboId) {
        cargarCombo(comboId).deactivate();
    }

    /** Its tarifas may have been deactivated meanwhile: the combo comes back only if they are active. */
    @Transactional
    public void reactivarCombo(@NotNull Long comboId) {
        Combo combo = cargarCombo(comboId);
        exigirTarifasActivas(combo.getTarifaIds());
        combo.activate();
    }

    // ---------- helpers ----------

    private Map<Long, Tarifa> tarifasPorId() {
        return tarifasDeProductos.tarifasPorId();
    }

    private Set<Long> exigirTarifasActivas(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new DatoInvalidoException("El combo tiene que admitir al menos una tarifa");
        }
        Set<Long> unicas = new LinkedHashSet<>(ids);
        Map<Long, Tarifa> encontradas = tarifas.findAllById(unicas).stream()
                .collect(Collectors.toMap(Tarifa::getId, Function.identity()));
        for (Long id : unicas) {
            Tarifa tarifa = encontradas.get(id);
            if (tarifa == null) {
                throw new DatoInvalidoException("No existe la tarifa %d".formatted(id));
            }
            if (!tarifa.isActivo()) {
                throw new ConflictoException("La tarifa '%s' está inactiva".formatted(tarifa.getNombre()));
            }
        }
        return unicas;
    }

    private void exigirProducto(Long productoId) {
        if (productos.nombresDe(Set.of(productoId)).isEmpty()) {
            throw new NoEncontradoException("No existe el producto %d".formatted(productoId));
        }
    }

    private Tarifa cargarTarifa(Long tarifaId) {
        return tarifas.findById(tarifaId)
                .orElseThrow(() -> new NoEncontradoException("No existe la tarifa %d".formatted(tarifaId)));
    }

    private Combo cargarCombo(Long comboId) {
        return combos.findById(comboId)
                .orElseThrow(() -> new NoEncontradoException("No existe el combo %d".formatted(comboId)));
    }

    private Tarifa guardar(Tarifa tarifa, String nombre) {
        try {
            return tarifas.saveAndFlush(tarifa);
        } catch (DataIntegrityViolationException e) {
            // Another request took the name between the check and the flush; the unique index stopped this one.
            throw tarifaDuplicada(nombre);
        }
    }

    private Combo guardar(Combo combo) {
        try {
            return combos.saveAndFlush(combo);
        } catch (DataIntegrityViolationException e) {
            throw comboDuplicado(combo.getNombre());
        }
    }

    private static TarifaVista vistaDe(Tarifa t) {
        return new TarifaVista(t.getId(), t.getNombre(), t.getPrecioUnidad(), t.precioMediaDocena(), t.precioDocena(),
                t.isComun(), t.isActivo(), t.getVersion());
    }

    private static ComboVista vistaDe(Combo c, Map<Long, Tarifa> tarifas) {
        List<ComboVista.TarifaAdmitida> admitidas = c.getTarifaIds().stream()
                .map(tarifas::get)
                .sorted((a, b) -> a.isComun() != b.isComun() ? (a.isComun() ? -1 : 1)
                        : a.getNombre().compareToIgnoreCase(b.getNombre()))
                .map(t -> new ComboVista.TarifaAdmitida(t.getId(), t.getNombre()))
                .toList();
        return new ComboVista(c.getId(), c.getNombre(), c.getCantidad(), c.getPrecio(), admitidas,
                c.getDias().stream().sorted().toList(), c.isActivo(), c.getVersion());
    }

    private static ConflictoException tarifaDuplicada(String nombre) {
        return new ConflictoException("Ya existe una tarifa llamada '%s'".formatted(nombre.strip()));
    }

    private static ConflictoException comboDuplicado(String nombre) {
        return new ConflictoException("Ya existe un combo llamado '%s'".formatted(nombre.strip()));
    }
}
