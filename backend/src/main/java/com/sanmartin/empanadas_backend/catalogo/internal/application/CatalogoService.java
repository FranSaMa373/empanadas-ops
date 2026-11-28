package com.sanmartin.empanadas_backend.catalogo.internal.application;

import com.sanmartin.empanadas_backend.catalogo.CantidadProducto;
import com.sanmartin.empanadas_backend.catalogo.ComboAplicado;
import com.sanmartin.empanadas_backend.catalogo.LineaPrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.PrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.internal.application.command.Cotizar;
import com.sanmartin.empanadas_backend.catalogo.internal.application.command.GuardarCombo;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.ComboVista;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.Cotizacion;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.MargenesCatalogo;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.TarifaDeProducto;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.TarifaVista;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.AsignacionTarifa;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.CalculadoraCombos;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.CalculadoraPrecios;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.Combo;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.LineaPrecio;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.LineaTarifada;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.MargenFormatos;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.OpcionCombo;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.PrecioConCombos;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.PrecioPedido;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.RangoMargen;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.Subtotal;
import com.sanmartin.empanadas_backend.catalogo.internal.domain.Tarifa;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.AsignacionTarifaRepository;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.ComboRepository;
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.TarifaRepository;
import com.sanmartin.empanadas_backend.productos.CostoProducto;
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
 * Tarifas, the tarifa of each product, combos, quotes and contribution margins.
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
        Combo combo = new Combo(cmd.nombre(), cmd.cantidad(), cmd.precio(), tarifaIds);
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
        combo.update(cmd.nombre(), cmd.cantidad(), cmd.precio(), tarifaIds);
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

    // ---------- margins and quotes ----------

    @Transactional(readOnly = true)
    public MargenesCatalogo margenes() {
        List<CostoProducto> activos = productos.activosConCosto();
        Map<Long, Tarifa> porId = tarifasPorId();
        Function<Long, Tarifa> tarifaDe = tarifaDeProducto(porId);

        List<MargenesCatalogo.MargenProducto> margenesProductos = activos.stream().map(p -> {
            Tarifa tarifa = tarifaDe.apply(p.id());
            return new MargenesCatalogo.MargenProducto(p.id(), p.nombre(), tarifa.getId(), tarifa.getNombre(),
                    tarifa.getPrecioUnidad(), p.estado(), p.centavosPorUnidad(),
                    MargenFormatos.de(tarifa.getPrecioUnidad(), p.centavosPorUnidad()));
        }).toList();

        List<MargenesCatalogo.MargenCombo> margenesCombos = combos.findAllConTarifas().stream()
                .filter(Combo::isActivo)
                .map(combo -> {
                    List<CostoProducto> admitidos = activos.stream()
                            .filter(p -> combo.admite(tarifaDe.apply(p.id()).getId()))
                            .toList();
                    int sinCosto = (int) admitidos.stream().filter(p -> !p.tieneCosto()).count();
                    RangoMargen rango = RangoMargen.de(combo.getPrecio(), combo.getCantidad(),
                            admitidos.stream().map(CostoProducto::centavosPorUnidad).toList());
                    return new MargenesCatalogo.MargenCombo(combo.getId(), combo.getNombre(), combo.getCantidad(),
                            combo.getPrecio(), admitidos.size(), sinCosto, rango);
                }).toList();

        return new MargenesCatalogo(margenesProductos, margenesCombos);
    }

    /**
     * What a set of empanadas costs. With a chosen combo: the combo's price when the empanadas fit it.
     * Without one: the cheapest mix of active combos plus the rest by unit, each product with its
     * tarifa ("internamente son todas surtidas"), so an offer that covers the order is never missed.
     */
    @Transactional(readOnly = true)
    public Cotizacion cotizar(@Valid @NotNull Cotizar cmd) {
        Set<Long> ids = cmd.lineas().stream().map(Cotizar.LineaACotizar::productoId).collect(Collectors.toSet());
        Map<Long, CostoProducto> estados = productos.costosDe(ids);
        Function<Long, Tarifa> tarifaDe = tarifaDeProducto(tarifasPorId());
        exigirCotizables(ids, estados, tarifaDe);

        PrecioPedido precio = CalculadoraPrecios.precioDe(cmd.lineas().stream()
                .map(l -> new LineaPrecio(l.productoId(), l.cantidad(), tarifaDe.apply(l.productoId()).getPrecioUnidad()))
                .toList());
        List<Cotizacion.LineaCotizada> lineas = precio.subtotales().stream()
                .map(s -> lineaDe(s, estados.get(s.productoId()).nombre(), tarifaDe.apply(s.productoId()).getNombre()))
                .toList();

        if (cmd.comboId() == null) {
            PrecioOptimo optimo = optimoDe(cmd.lineas().stream()
                    .map(l -> new CantidadProducto(l.productoId(), l.cantidad())).toList(), tarifaDe, true);
            return new Cotizacion(optimo.total(), optimo.totalPorUnidad(), null, null, lineas, optimo.combos(),
                    optimo.limiteSuperado());
        }
        Combo combo = combos.findById(cmd.comboId())
                .orElseThrow(() -> new DatoInvalidoException("No existe el combo %d".formatted(cmd.comboId())));
        if (!combo.isActivo()) {
            throw new ConflictoException("El combo '%s' está inactivo".formatted(combo.getNombre()));
        }
        int elegidas = lineas.stream().mapToInt(Cotizacion.LineaCotizada::cantidad).sum();
        if (elegidas != combo.getCantidad()) {
            throw new DatoInvalidoException("El combo '%s' lleva %d empanadas y elegiste %d"
                    .formatted(combo.getNombre(), combo.getCantidad(), elegidas));
        }
        for (Long id : ids) {
            Tarifa tarifa = tarifaDe.apply(id);
            if (!combo.admite(tarifa.getId())) {
                throw new DatoInvalidoException("El combo '%s' no admite empanadas de la tarifa '%s' (%s)"
                        .formatted(combo.getNombre(), tarifa.getNombre(), estados.get(id).nombre()));
            }
        }
        return new Cotizacion(combo.getPrecio(), precio.total(), combo.getId(), combo.getNombre(), lineas,
                List.of(new ComboAplicado(combo.getId(), combo.getNombre(), combo.getCantidad(), combo.getPrecio(), 1)),
                false);
    }

    /**
     * The price of an order for other modules ({@code PreciosPedidos}): the cheapest mix of active
     * combos plus the rest by unit, or everything by unit when {@code usarCombos} is false.
     * Rejects like {@link #cotizar}: 400 for an empty order, a bad quantity or an unknown product,
     * 409 for an inactive product or a tarifa without price.
     */
    @Transactional(readOnly = true)
    public PrecioOptimo precioOptimo(List<CantidadProducto> cantidades, boolean usarCombos) {
        if (cantidades == null || cantidades.isEmpty()) {
            throw new DatoInvalidoException("Elegí al menos una empanada");
        }
        for (CantidadProducto c : cantidades) {
            if (c == null || c.productoId() == null) {
                throw new DatoInvalidoException("Falta el producto");
            }
            if (c.cantidad() == null) {
                throw new DatoInvalidoException("Falta la cantidad");
            }
            if (c.cantidad() < 1) {
                throw new DatoInvalidoException("La cantidad tiene que ser mayor a 0");
            }
        }
        Set<Long> ids = cantidades.stream().map(CantidadProducto::productoId).collect(Collectors.toSet());
        Function<Long, Tarifa> tarifaDe = tarifaDeProducto(tarifasPorId());
        exigirCotizables(ids, productos.costosDe(ids), tarifaDe);
        return optimoDe(cantidades, tarifaDe, usarCombos);
    }

    /** The products must exist, be active and have a priced tarifa. */
    private static void exigirCotizables(Set<Long> ids, Map<Long, CostoProducto> estados,
                                         Function<Long, Tarifa> tarifaDe) {
        for (Long id : ids) {
            CostoProducto producto = estados.get(id);
            if (producto == null) {
                throw new DatoInvalidoException("No existe el producto %d".formatted(id));
            }
            if (!producto.activo()) {
                throw new ConflictoException("El producto '%s' está inactivo".formatted(producto.nombre()));
            }
            Tarifa tarifa = tarifaDe.apply(id);
            if (tarifa.getPrecioUnidad() == null) {
                throw new ConflictoException("La tarifa '%s' todavía no tiene precio".formatted(tarifa.getNombre()));
            }
        }
    }

    /** Runs {@link CalculadoraCombos} over the active combos; products already checked. */
    private PrecioOptimo optimoDe(List<CantidadProducto> cantidades, Function<Long, Tarifa> tarifaDe, boolean usarCombos) {
        List<LineaTarifada> lineas = cantidades.stream().map(c -> {
            Tarifa tarifa = tarifaDe.apply(c.productoId());
            return new LineaTarifada(c.productoId(), tarifa.getId(), c.cantidad(), tarifa.getPrecioUnidad());
        }).toList();
        Map<Long, Combo> activos = usarCombos
                ? combos.findAllConTarifas().stream().filter(Combo::isActivo)
                        .collect(Collectors.toMap(Combo::getId, Function.identity(), (a, b) -> a))
                : Map.of();
        PrecioConCombos precio = CalculadoraCombos.optimo(lineas, activos.values().stream()
                .map(c -> new OpcionCombo(c.getId(), c.getCantidad(), c.getPrecio(), c.getTarifaIds()))
                .toList(), usarCombos);

        Map<Long, Long> tarifaDeProducto = lineas.stream()
                .collect(Collectors.toMap(LineaTarifada::productoId, LineaTarifada::tarifaId, (a, b) -> a));
        return new PrecioOptimo(precio.total(), precio.totalPorUnidad(),
                precio.combos().stream().map(u -> {
                    Combo c = activos.get(u.comboId());
                    return new ComboAplicado(c.getId(), c.getNombre(), c.getCantidad(), c.getPrecio(), u.veces());
                }).toList(),
                precio.productos().stream()
                        .map(p -> new LineaPrecioOptimo(p.productoId(), tarifaDeProducto.get(p.productoId()), p.cantidad(),
                                p.sueltas(), p.precioUnidad(), p.subtotalSueltas()))
                        .toList(),
                precio.limiteSuperado());
    }

    // ---------- helpers ----------

    private Map<Long, Tarifa> tarifasPorId() {
        return tarifas.findAll().stream().collect(Collectors.toMap(Tarifa::getId, Function.identity()));
    }

    /** Assigned tarifa, or Común when the product has no row. */
    private Function<Long, Tarifa> tarifaDeProducto(Map<Long, Tarifa> porId) {
        Map<Long, Long> asignadas = asignaciones.findAll().stream()
                .collect(Collectors.toMap(AsignacionTarifa::getProductoId, AsignacionTarifa::getTarifaId));
        Tarifa comun = porId.values().stream().filter(Tarifa::isComun).findFirst()
                .orElseThrow(() -> new IllegalStateException("Falta la tarifa Común (V14)"));
        return productoId -> {
            Long tarifaId = asignadas.get(productoId);
            return tarifaId == null ? comun : porId.get(tarifaId);
        };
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
        return new ComboVista(c.getId(), c.getNombre(), c.getCantidad(), c.getPrecio(), admitidas, c.isActivo(),
                c.getVersion());
    }

    private static Cotizacion.LineaCotizada lineaDe(Subtotal s, String nombre, String tarifa) {
        return new Cotizacion.LineaCotizada(s.productoId(), nombre, tarifa, s.cantidad(), s.precioUnidad(), s.subtotal());
    }

    private static ConflictoException tarifaDuplicada(String nombre) {
        return new ConflictoException("Ya existe una tarifa llamada '%s'".formatted(nombre.strip()));
    }

    private static ConflictoException comboDuplicado(String nombre) {
        return new ConflictoException("Ya existe un combo llamado '%s'".formatted(nombre.strip()));
    }
}
