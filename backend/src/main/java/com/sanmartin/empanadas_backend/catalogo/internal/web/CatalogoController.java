package com.sanmartin.empanadas_backend.catalogo.internal.web;

import com.sanmartin.empanadas_backend.catalogo.internal.application.CatalogoService;
import com.sanmartin.empanadas_backend.catalogo.internal.application.PreciosCatalogoService;
import com.sanmartin.empanadas_backend.catalogo.internal.application.command.Cotizar;
import com.sanmartin.empanadas_backend.catalogo.internal.application.command.GuardarCombo;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.ComboVista;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.Cotizacion;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.MargenesCatalogo;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.TarifaDeProducto;
import com.sanmartin.empanadas_backend.catalogo.internal.application.query.TarifaVista;
import com.sanmartin.empanadas_backend.shared.idempotencia.Idempotente;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Prices: tarifas (unit price), the tarifa of each product, combos, quotes and margins. Owner only. */
@RestController
@RequestMapping("/api/catalogo")
@RequiredArgsConstructor
public class CatalogoController {

    private final CatalogoService service;
    private final PreciosCatalogoService precios;

    // ---------- tarifas ----------

    /** Común first, then by name; inactive ones included (the screen filters). */
    @GetMapping("/tarifas")
    public List<TarifaVista> tarifas() {
        return service.listTarifas();
    }

    @PostMapping("/tarifas")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public TarifaVista crearTarifa(@Valid @RequestBody TarifaRequest request) {
        return service.crearTarifa(request.nombre(), request.precioUnidad());
    }

    @PutMapping("/tarifas/{id}")
    public TarifaVista actualizarTarifa(@PathVariable Long id, @Valid @RequestBody ActualizarTarifaRequest request) {
        return service.updateTarifa(id, request.nombre(), request.precioUnidad(), request.version());
    }

    /** 409 for Común and for a tarifa used by a product or an active combo. */
    @PostMapping("/tarifas/{id}/desactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void desactivarTarifa(@PathVariable Long id) {
        service.desactivarTarifa(id);
    }

    @PostMapping("/tarifas/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void reactivarTarifa(@PathVariable Long id) {
        service.reactivarTarifa(id);
    }

    // ---------- tarifa of a product ----------

    @GetMapping("/productos/{productoId}/tarifa")
    public TarifaDeProducto tarifaDeProducto(@PathVariable Long productoId) {
        return service.tarifaDe(productoId);
    }

    /** Replaces the product's tarifa (choosing Común goes back to the default). Same body twice = same result. */
    @PutMapping("/productos/{productoId}/tarifa")
    public TarifaDeProducto asignarTarifa(@PathVariable Long productoId, @Valid @RequestBody AsignarTarifaRequest request) {
        return service.asignarTarifa(productoId, request.tarifaId());
    }

    // ---------- combos ----------

    @GetMapping("/combos")
    public List<ComboVista> combos() {
        return service.listCombos();
    }

    @PostMapping("/combos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    public ComboVista crearCombo(@Valid @RequestBody GuardarCombo request) {
        return service.crearCombo(request);
    }

    @PutMapping("/combos/{id}")
    public ComboVista actualizarCombo(@PathVariable Long id, @Valid @RequestBody ActualizarComboRequest request) {
        return service.updateCombo(id,
                new GuardarCombo(request.nombre(), request.cantidad(), request.precio(), request.tarifaIds(),
                        request.dias()),
                request.version());
    }

    @PostMapping("/combos/{id}/desactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void desactivarCombo(@PathVariable Long id) {
        service.desactivarCombo(id);
    }

    @PostMapping("/combos/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Idempotente
    public void reactivarCombo(@PathVariable Long id) {
        service.reactivarCombo(id);
    }

    // ---------- margins and quotes ----------

    /** Contribution margins (price − empanada cost) of active products and combos. */
    @GetMapping("/margenes")
    public MargenesCatalogo margenes() {
        return precios.margenes();
    }

    /**
     * Computes a price; stores nothing (POST only because the body is a list). Without {@code dia} it
     * simulates today's business day, like an order taken now.
     */
    @PostMapping("/cotizacion")
    public Cotizacion cotizar(@Valid @RequestBody Cotizar request) {
        return precios.cotizar(request);
    }
}
