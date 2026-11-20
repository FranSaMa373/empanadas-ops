package com.sanmartin.empanadas_backend.finanzas.internal.web;

import com.sanmartin.empanadas_backend.finanzas.internal.application.EstadoCostoFijo;
import com.sanmartin.empanadas_backend.finanzas.internal.application.FinanzasService;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.ConfiguracionFinanzas;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.CostoFijoDetalle;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.CostoFijoFila;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.EquilibrioVista;
import com.sanmartin.empanadas_backend.finanzas.internal.application.query.ResumenCostosFijos;
import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Fixed costs, their totals, days open and break-even. Owner only. */
@RestController
@RequestMapping("/api/finanzas")
@RequiredArgsConstructor
public class FinanzasController {

    private final FinanzasService service;

    // ---------- fixed costs ----------

    /** By concept; active ones unless asked otherwise. */
    @GetMapping("/costos-fijos")
    public List<CostoFijoFila> costos(@RequestParam(defaultValue = "ACTIVOS") EstadoCostoFijo estado) {
        return service.listCostos(estado);
    }

    /** With every amount it had, newest first. */
    @GetMapping("/costos-fijos/{id}")
    public CostoFijoDetalle costo(@PathVariable Long id) {
        return service.costo(id);
    }

    @PostMapping("/costos-fijos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public CostoFijoDetalle crearCosto(@Valid @RequestBody CrearCostoFijoRequest request) {
        return service.crearCosto(request.concepto(), request.categoria(), request.frecuencia(), request.monto(),
                request.vigenteDesde());
    }

    @PutMapping("/costos-fijos/{id}")
    public CostoFijoDetalle actualizarCosto(@PathVariable Long id, @Valid @RequestBody ActualizarCostoFijoRequest request) {
        return service.updateCosto(id, request.concepto(), request.categoria(), request.frecuencia(), request.version());
    }

    /** A new amount (the previous ones stay in the history). 409 when that date already has one. */
    @PostMapping("/costos-fijos/{id}/montos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public CostoFijoDetalle agregarMonto(@PathVariable Long id, @Valid @RequestBody AgregarMontoRequest request) {
        return service.agregarMonto(id, request.monto(), request.vigenteDesde());
    }

    @PostMapping("/costos-fijos/{id}/desactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void desactivarCosto(@PathVariable Long id) {
        service.desactivarCosto(id);
    }

    @PostMapping("/costos-fijos/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void reactivarCosto(@PathVariable Long id) {
        service.reactivarCosto(id);
    }

    /** Active costs per week and per month, in total and per category. */
    @GetMapping("/resumen")
    public ResumenCostosFijos resumen() {
        return service.resumen();
    }

    // ---------- days open ----------

    @GetMapping("/configuracion")
    public ConfiguracionFinanzas configuracion() {
        return service.configuracion();
    }

    @PutMapping("/configuracion")
    public ConfiguracionFinanzas actualizarConfiguracion(@Valid @RequestBody ConfiguracionFinanzasRequest request) {
        return service.actualizarDiasAbiertos(request.diasAbiertos());
    }

    // ---------- break-even ----------

    /** Dozens per week and per day to cover the fixed costs, from the product that leaves the most to the least. */
    @GetMapping("/equilibrio")
    public EquilibrioVista equilibrio() {
        return service.equilibrio();
    }
}
