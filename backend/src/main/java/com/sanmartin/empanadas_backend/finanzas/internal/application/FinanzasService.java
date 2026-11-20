package com.sanmartin.empanadas_backend.finanzas.internal.application;

import com.sanmartin.empanadas_backend.catalogo.MargenesProductos;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.ConfiguracionFinanzas;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.CostoFijoDetalle;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.CostoFijoFila;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.EquilibrioVista;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.MontoHistorico;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.ResumenCostosFijos;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.TotalCategoria;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.CalculadoraEquilibrio;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.CategoriaCosto;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.CostoFijo;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.CostoFijoMonto;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.Frecuencia;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.ProductoEquilibrio;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.PuntoEquilibrio;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.TotalFijo;
import com.sanmartin.empanadas_backend.finanzas.internal.infrastructure.persistence.ConfiguracionFinanzasRepository;
import com.sanmartin.empanadas_backend.finanzas.internal.infrastructure.persistence.CostoFijoRepository;
import com.sanmartin.empanadas_backend.shared.config.ClockConfig;
import com.sanmartin.empanadas_backend.shared.exception.ConflictoException;
import com.sanmartin.empanadas_backend.shared.exception.NoEncontradoException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Fixed costs with their amount history, their totals per week and per month, the days open and
 * the break-even range. Lists are not paginated: a shop has a few dozen fixed costs at most.
 */
@Service
@Validated
@RequiredArgsConstructor
public class FinanzasService {

    static final String EDICION_CONCURRENTE = "Alguien más lo modificó mientras lo editabas. Recargá y volvé a intentar.";
    static final int DIAS_ABIERTOS_POR_DEFECTO = 6;
    private static final String DIAS_FUERA_DE_RANGO = "Los días abiertos tienen que ser entre 1 y 7";

    private final CostoFijoRepository costos;
    private final ConfiguracionFinanzasRepository configuracion;
    private final MargenesProductos margenes;
    private final Clock clock;

    // ---------- fixed costs ----------

    /** By concept. */
    @Transactional(readOnly = true)
    public List<CostoFijoFila> listCostos(EstadoCostoFijo estado) {
        Boolean activo = switch (estado == null ? EstadoCostoFijo.ACTIVOS : estado) {
            case ACTIVOS -> true;
            case INACTIVOS -> false;
            case TODOS -> null;
        };
        LocalDate hoy = hoy();
        return costos.findConMontos(activo).stream().map(c -> filaDe(c, hoy)).toList();
    }

    @Transactional(readOnly = true)
    public CostoFijoDetalle costo(@NotNull Long costoId) {
        return detalleDe(cargar(costoId), hoy());
    }

    /** @param vigenteDesde null = today */
    @Transactional
    public CostoFijoDetalle crearCosto(@NotBlank(message = "El concepto es obligatorio") String concepto,
                                       @NotNull(message = "La categoría es obligatoria") CategoriaCosto categoria,
                                       @NotNull(message = "La frecuencia es obligatoria") Frecuencia frecuencia,
                                       @NotNull(message = "El monto es obligatorio") Long monto,
                                       LocalDate vigenteDesde) {
        if (costos.existsByConceptoIgnoreCase(concepto.strip())) {
            throw conceptoDuplicado(concepto);
        }
        LocalDate hoy = hoy();
        CostoFijo costo = new CostoFijo(concepto, categoria, frecuencia, monto, vigenteDesde, hoy);
        try {
            return detalleDe(costos.saveAndFlush(costo), hoy);
        } catch (DataIntegrityViolationException e) {
            // Another request took the concept between the check and the flush; the unique index stopped this one.
            throw conceptoDuplicado(concepto);
        }
    }

    /** Rename, recategorize or change the frequency. Amounts change only by adding one. */
    @Transactional
    public CostoFijoDetalle updateCosto(@NotNull Long costoId,
                                        @NotBlank(message = "El concepto es obligatorio") String concepto,
                                        @NotNull(message = "La categoría es obligatoria") CategoriaCosto categoria,
                                        @NotNull(message = "La frecuencia es obligatoria") Frecuencia frecuencia,
                                        @NotNull(message = "Falta la versión") Long version) {
        CostoFijo costo = cargar(costoId);
        if (costo.getVersion() != version) {
            throw new ConflictoException(EDICION_CONCURRENTE);
        }
        if (costos.existsByConceptoIgnoreCaseAndIdNot(concepto.strip(), costoId)) {
            throw conceptoDuplicado(concepto);
        }
        costo.update(concepto, categoria, frecuencia);
        try {
            return detalleDe(costos.saveAndFlush(costo), hoy());
        } catch (DataIntegrityViolationException e) {
            throw conceptoDuplicado(concepto);
        }
    }

    /** @param vigenteDesde null = today; never in the future */
    @Transactional
    public CostoFijoDetalle agregarMonto(@NotNull Long costoId,
                                         @NotNull(message = "El monto es obligatorio") Long monto,
                                         LocalDate vigenteDesde) {
        CostoFijo costo = cargar(costoId);
        LocalDate hoy = hoy();
        CostoFijoMonto nuevo = costo.agregarMonto(monto, vigenteDesde, hoy);
        try {
            return detalleDe(costos.saveAndFlush(costo), hoy);
        } catch (DataIntegrityViolationException e) {
            // Two requests added the same date at once.
            throw costo.montoDuplicado(nuevo.getVigenteDesde());
        }
    }

    @Transactional
    public void desactivarCosto(@NotNull Long costoId) {
        cargar(costoId).deactivate();
    }

    @Transactional
    public void reactivarCosto(@NotNull Long costoId) {
        CostoFijo costo = cargar(costoId);
        costo.activate();
    }

    /** Active costs only; every total rounded once from the exact sum. */
    @Transactional(readOnly = true)
    public ResumenCostosFijos resumen() {
        LocalDate hoy = hoy();
        List<CostoFijo> activos = costos.findConMontos(true);
        TotalFijo total = TotalFijo.CERO;
        Map<CategoriaCosto, TotalFijo> porCategoria = new EnumMap<>(CategoriaCosto.class);
        Map<CategoriaCosto, Integer> cantidades = new EnumMap<>(CategoriaCosto.class);
        for (CostoFijo costo : activos) {
            TotalFijo linea = costo.totalVigente(hoy);
            total = total.mas(linea);
            porCategoria.merge(costo.getCategoria(), linea, TotalFijo::mas);
            cantidades.merge(costo.getCategoria(), 1, Integer::sum);
        }
        List<TotalCategoria> categorias = new ArrayList<>();
        porCategoria.forEach((categoria, t) ->
                categorias.add(new TotalCategoria(categoria, cantidades.get(categoria), t.semanal(), t.mensual())));
        return new ResumenCostosFijos(activos.size(), total.semanal(), total.mensual(), categorias);
    }

    // ---------- days open ----------

    @Transactional(readOnly = true)
    public ConfiguracionFinanzas configuracion() {
        return new ConfiguracionFinanzas(diasAbiertos());
    }

    @Transactional
    public ConfiguracionFinanzas actualizarDiasAbiertos(
            @NotNull(message = "Faltan los días abiertos")
            @Min(value = 1, message = DIAS_FUERA_DE_RANGO)
            @Max(value = 7, message = DIAS_FUERA_DE_RANGO) Integer dias) {
        configuracion.guardarDiasAbiertos(dias, clock.instant());
        return new ConfiguracionFinanzas(dias);
    }

    // ---------- break-even ----------

    /** Active fixed costs per week against the margin of each active product (catalog). */
    @Transactional(readOnly = true)
    public EquilibrioVista equilibrio() {
        long semanal = resumen().semanal();
        int dias = diasAbiertos();
        List<ProductoEquilibrio> productos = margenes.margenesPorUnidad().stream()
                .map(m -> new ProductoEquilibrio(m.productoId(), m.nombre(), m.margenUnidad()))
                .toList();
        PuntoEquilibrio punto = CalculadoraEquilibrio.calcular(semanal, dias, productos);
        return new EquilibrioVista(semanal, dias, punto.minimo(), punto.maximo(), punto.sinMargen(), punto.noCubren());
    }

    // ---------- helpers ----------

    private int diasAbiertos() {
        return configuracion.diasAbiertos().orElse(DIAS_ABIERTOS_POR_DEFECTO);
    }

    /** Business dates are in Argentina's zone. */
    private LocalDate hoy() {
        return LocalDate.now(clock.withZone(ClockConfig.ZONA_NEGOCIO));
    }

    private CostoFijo cargar(Long costoId) {
        return costos.findConMontos(costoId)
                .orElseThrow(() -> new NoEncontradoException("No existe el costo fijo %d".formatted(costoId)));
    }

    private static CostoFijoFila filaDe(CostoFijo c, LocalDate hoy) {
        CostoFijoMonto actual = c.montoVigente(hoy);
        TotalFijo total = c.totalVigente(hoy);
        return new CostoFijoFila(c.getId(), c.getConcepto(), c.getCategoria(), c.getFrecuencia(), actual.getMonto(),
                actual.getVigenteDesde(), total.semanal(), total.mensual(), c.isActivo(), c.getVersion());
    }

    private static CostoFijoDetalle detalleDe(CostoFijo c, LocalDate hoy) {
        CostoFijoFila f = filaDe(c, hoy);
        List<MontoHistorico> historial = c.historial().stream()
                .map(m -> new MontoHistorico(m.getId(), m.getMonto(), m.getVigenteDesde(), m.getCreadoEn()))
                .toList();
        return new CostoFijoDetalle(f.id(), f.concepto(), f.categoria(), f.frecuencia(), f.montoActual(),
                f.vigenteDesde(), f.semanal(), f.mensual(), f.activo(), f.version(), historial);
    }

    private static ConflictoException conceptoDuplicado(String concepto) {
        return new ConflictoException("Ya existe un costo fijo llamado '%s'".formatted(concepto.strip()));
    }
}
