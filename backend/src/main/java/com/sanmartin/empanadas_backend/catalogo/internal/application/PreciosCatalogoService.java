package com.sanmartin.empanadas_backend.catalogo.internal.application;

import com.sanmartin.empanadas_backend.catalogo.CantidadProducto;
import com.sanmartin.empanadas_backend.catalogo.ComboAplicado;
import com.sanmartin.empanadas_backend.catalogo.LineaPrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.PrecioOptimo;
import com.sanmartin.empanadas_backend.catalogo.internal.application.command.Cotizar;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.Cotizacion;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.MargenesCatalogo;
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
import com.sanmartin.empanadas_backend.catalogo.internal.infrastructure.persistence.ComboRepository;
import com.sanmartin.empanadas_backend.productos.CostoProducto;
import com.sanmartin.empanadas_backend.productos.RecetasProductos;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What the catalog's prices give: contribution margins, quotes and the cheapest price of an order
 * with the active combos. Tarifas, combos and assignments are edited in {@link CatalogoService}.
 */
@Service
@Validated
@RequiredArgsConstructor
public class PreciosCatalogoService {

    private final ComboRepository combos;
    private final RecetasProductos productos;
    private final TarifasDeProductos tarifas;

    @Transactional(readOnly = true)
    public MargenesCatalogo margenes() {
        List<CostoProducto> activos = productos.activosConCosto();
        Function<Long, Tarifa> tarifaDe = tarifas.tarifaDeProducto(tarifas.tarifasPorId());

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
        Function<Long, Tarifa> tarifaDe = tarifas.tarifaDeProducto(tarifas.tarifasPorId());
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
        Function<Long, Tarifa> tarifaDe = tarifas.tarifaDeProducto(tarifas.tarifasPorId());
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

    private static Cotizacion.LineaCotizada lineaDe(Subtotal s, String nombre, String tarifa) {
        return new Cotizacion.LineaCotizada(s.productoId(), nombre, tarifa, s.cantidad(), s.precioUnidad(), s.subtotal());
    }
}
